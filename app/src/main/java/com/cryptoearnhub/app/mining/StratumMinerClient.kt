package com.cryptoearnhub.app.mining

import com.cryptoearnhub.app.data.MiningPoolPreset
import com.cryptoearnhub.app.data.StratumJob
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class StratumMinerClient(
    private val preset: MiningPoolPreset,
    private val walletAddress: String,
    private val workerName: String,
    private val onJobReceived: (StratumJob) -> Unit,
    private val onShareResult: (accepted: Boolean, message: String) -> Unit,
    private val onLog: (String) -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val rpcIdCounter = AtomicInteger(1)
    private val pendingSubmitIds = mutableSetOf<Int>()

    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null
    private var keepAliveJob: Job? = null
    private var sessionId: String = ""

    suspend fun connectAndRun(scope: CoroutineScope) = withContext(Dispatchers.IO) {
        onLog("Connecting to ${preset.host}:${preset.port} (TLS=${preset.useTls})...")
        val rawSocket = Socket()
        rawSocket.connect(InetSocketAddress(preset.host, preset.port), 12_000)

        val activeSocket: Socket = if (preset.useTls) {
            val ssl = (SSLSocketFactory.getDefault() as javax.net.ssl.SSLSocketFactory).createSocket(
                rawSocket,
                preset.host,
                preset.port,
                true
            ) as SSLSocket
            ssl.startHandshake()
            ssl
        } else rawSocket

        socket = activeSocket
        writer = BufferedWriter(OutputStreamWriter(activeSocket.getOutputStream(), Charsets.UTF_8))
        val reader = BufferedReader(InputStreamReader(activeSocket.getInputStream(), Charsets.UTF_8))

        sendLogin()

        keepAliveJob = scope.launch(Dispatchers.IO) {
            while (isActive && !activeSocket.isClosed) {
                delay(45_000)
                if (sessionId.isNotEmpty()) {
                    sendJson("""{"id":${rpcIdCounter.getAndIncrement()},"jsonrpc":"2.0","method":"keepalived","params":{"id":"$sessionId"}}""")
                }
            }
        }

        readerJob = scope.launch(Dispatchers.IO) {
            try {
                while (isActive && !activeSocket.isClosed) {
                    val line = reader.readLine() ?: break
                    handleIncomingLine(line)
                }
            } catch (e: Exception) {
                if (isActive) onLog("Stratum read error: ${e.message}")
            }
        }
        readerJob?.join()
    }

    private fun sendLogin() {
        val loginId = rpcIdCounter.getAndIncrement()
        val payload = buildJsonObject {
            put("id", loginId)
            put("jsonrpc", "2.0")
            put("method", "login")
            putJsonObject("params") {
                put("login", walletAddress)
                put("pass", workerName)
                put("agent", "CryptoEarnHub-Android/1.0")
                putJsonArray("algo") { add("rx/0") }
            }
        }.toString()
        sendJson(payload)
    }

    fun submitShare(jobId: String, nonceHex: String, resultHex: String) {
        if (sessionId.isEmpty()) return
        val id = rpcIdCounter.getAndIncrement()
        synchronized(pendingSubmitIds) { pendingSubmitIds.add(id) }
        val payload = buildJsonObject {
            put("id", id)
            put("jsonrpc", "2.0")
            put("method", "submit")
            putJsonObject("params") {
                put("id", sessionId)
                put("job_id", jobId)
                put("nonce", nonceHex)
                put("result", resultHex)
            }
        }.toString()
        sendJson(payload)
    }

    @Synchronized
    private fun sendJson(line: String) {
        try {
            writer?.write(line)
            writer?.write("\n")
            writer?.flush()
        } catch (e: Exception) {
            onLog("Send failed: ${e.message}")
        }
    }

    private fun handleIncomingLine(line: String) {
        val obj = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: return
        val method = obj["method"]?.jsonPrimitive?.contentOrNull
        val id = obj["id"]?.jsonPrimitive?.intOrNull

        if (method == "job") {
            val params = obj["params"]?.jsonObject ?: return
            parseAndEmitJob(params)
            return
        }

        val errorObj = obj["error"]?.takeUnless { it is JsonNull }?.jsonObject
        if (errorObj != null) {
            val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull ?: "Unknown pool error"
            val isSubmit = id != null && synchronized(pendingSubmitIds) { pendingSubmitIds.remove(id) }
            if (isSubmit) onShareResult(false, msg) else onLog("Pool error: $msg")
            return
        }

        val result = obj["result"]?.jsonObject ?: return
        if (result.containsKey("job")) {
            sessionId = result["id"]?.jsonPrimitive?.contentOrNull ?: ""
            onLog("Logged in to ${preset.displayName} (session=${sessionId.take(8)}...)")
            result["job"]?.jsonObject?.let { parseAndEmitJob(it) }
            return
        }

        if (id != null && synchronized(pendingSubmitIds) { pendingSubmitIds.remove(id) }) {
            val status = result["status"]?.jsonPrimitive?.contentOrNull ?: "OK"
            onShareResult(status == "OK", status)
        }
    }

    private fun parseAndEmitJob(jobObj: JsonObject) {
        val jobId = jobObj["job_id"]?.jsonPrimitive?.contentOrNull ?: return
        val blob = jobObj["blob"]?.jsonPrimitive?.contentOrNull ?: return
        val target = jobObj["target"]?.jsonPrimitive?.contentOrNull ?: return
        val seedHash = jobObj["seed_hash"]?.jsonPrimitive?.contentOrNull ?: return
        val height = jobObj["height"]?.jsonPrimitive?.longOrNull ?: 0L

        onLog("New job #$height | target=$target")
        onJobReceived(
            StratumJob(
                sessionId = sessionId,
                jobId = jobId,
                blobHex = blob,
                targetHex = target,
                seedHashHex = seedHash,
                height = height
            )
        )
    }

    fun close() {
        keepAliveJob?.cancel()
        readerJob?.cancel()
        runCatching { socket?.close() }
        socket = null
    }
}
