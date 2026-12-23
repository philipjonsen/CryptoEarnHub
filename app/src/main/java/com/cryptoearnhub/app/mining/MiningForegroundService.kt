package com.cryptoearnhub.app.mining

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.cryptoearnhub.app.data.MinerLiveTelemetry
import com.cryptoearnhub.app.data.MiningPoolPreset
import com.cryptoearnhub.app.data.StratumJob
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class MiningForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.cryptoearnhub.app.START_MINING"
        const val ACTION_STOP = "com.cryptoearnhub.app.STOP_MINING"
        const val EXTRA_WALLET = "wallet"
        const val EXTRA_WORKER = "worker"
        const val EXTRA_POOL = "pool"
        const val EXTRA_THREADS = "threads"
        const val EXTRA_MAX_TEMP_C = "max_temp_c"

        private const val CHANNEL_ID = "mining_channel"
        private const val NOTIF_ID = 1001

        private val _telemetry = MutableStateFlow(MinerLiveTelemetry())
        val telemetry: StateFlow<MinerLiveTelemetry> = _telemetry.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var miningSupervisorJob: Job? = null
    private var stratumClient: StratumMinerClient? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val currentJob = AtomicReference<StratumJob?>(null)
    private val hashCounter = AtomicLong(0L)
    private val nonceCounter = AtomicLong(0L)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val wallet = intent.getStringExtra(EXTRA_WALLET).orEmpty()
                val worker = intent.getStringExtra(EXTRA_WORKER).orEmpty().ifBlank { "android-rig" }
                val poolName = intent.getStringExtra(EXTRA_POOL) ?: MiningPoolPreset.SUPPORT_XMR.name
                val preset = runCatching { MiningPoolPreset.valueOf(poolName) }
                    .getOrDefault(MiningPoolPreset.SUPPORT_XMR)
                val threads = intent.getIntExtra(EXTRA_THREADS, 2).coerceIn(1, 6)
                val maxTempC = intent.getFloatExtra(EXTRA_MAX_TEMP_C, 42f)

                startForeground(NOTIF_ID, buildNotification("Initializing RandomX engine..."))
                startMining(preset, wallet, worker, threads, maxTempC)
            }
            ACTION_STOP -> {
                stopMining()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startMining(
        preset: MiningPoolPreset,
        wallet: String,
        worker: String,
        threads: Int,
        maxTempC: Float
    ) {
        if (!NativeRandomX.isAvailable()) {
            appendLog("Mining disabled in this build flavor or native lib missing.")
            _telemetry.update { it.copy(isMining = false, statusMessage = "Mining Unavailable") }
            stopSelf()
            return
        }

        miningSupervisorJob?.cancel()
        acquireWakeLock()

        _telemetry.update {
            it.copy(isMining = true, statusMessage = "Connecting to ${preset.displayName}...")
        }

        miningSupervisorJob = serviceScope.launch {
            stratumClient = StratumMinerClient(
                preset = preset,
                walletAddress = wallet,
                workerName = worker,
                onJobReceived = { job ->
                    currentJob.set(job)
                    nonceCounter.set(0L)
                    _telemetry.update {
                        it.copy(
                            currentJobHeight = job.height,
                            statusMessage = "Mining Block #${job.height}"
                        )
                    }
                },
                onShareResult = { accepted, msg ->
                    _telemetry.update {
                        if (accepted) it.copy(acceptedSharesSession = it.acceptedSharesSession + 1)
                        else it.copy(rejectedSharesSession = it.rejectedSharesSession + 1)
                    }
                    appendLog(if (accepted) "Share ACCEPTED ($msg)" else "Share REJECTED: $msg")
                },
                onLog = { appendLog(it) }
            )

            // Network loop
            val networkJob = launch(Dispatchers.IO) {
                runCatching { stratumClient?.connectAndRun(this) }
                    .onFailure { appendLog("Pool disconnected: ${it.message}") }
            }

            // Worker threads
            val workerJobs = (0 until threads).map { threadIdx ->
                launch(Dispatchers.Default) {
                    runWorkerLoop(threadIdx)
                }
            }

            // Telemetry + thermal guard loop
            val monitorJob = launch {
                var lastCheckMs = System.currentTimeMillis()
                while (isActive) {
                    delay(2_000)
                    val now = System.currentTimeMillis()
                    val elapsedSec = ((now - lastCheckMs).coerceAtLeast(1)) / 1000.0
                    lastCheckMs = now

                    val hashes = hashCounter.getAndSet(0L)
                    val hs = hashes / elapsedSec
                    val (tempC, pct) = readBatteryStatus()

                    _telemetry.update { state ->
                        val nextHist = (state.hashrateHistory + hs.toFloat()).takeLast(30)
                        state.copy(
                            localHashrateHs = hs,
                            hashrateHistory = nextHist,
                            batteryTempC = tempC,
                            batteryPercent = pct
                        )
                    }

                    updateNotification("Mining: ${"%.1f".format(hs)} H/s | ${"%.1f".format(tempC)}°C")

                    if (tempC >= maxTempC || pct <= 15) {
                        appendLog("Thermal/battery guard triggered (${tempC}°C, $pct%). Stopping miner.")
                        stopMining()
                        stopSelf()
                        break
                    }
                }
            }

            joinAll(networkJob, monitorJob, *workerJobs.toTypedArray())
        }
    }

    private suspend fun runWorkerLoop(threadIdx: Int) {
        var vmPtr = 0L
        var activeSeed = ""
        val batchSize = 32

        try {
            while (currentCoroutineContext().isActive) {
                val job = currentJob.get()
                if (job == null) {
                    delay(250)
                    continue
                }

                if (job.seedHashHex != activeSeed) {
                    if (vmPtr != 0L) {
                        NativeRandomX.destroyVm(vmPtr)
                        vmPtr = 0L
                    }
                    if (!NativeRandomX.initSeed(job.seedHashHex)) {
                        appendLog("Thread $threadIdx: Failed RandomX cache init")
                        delay(2_000)
                        continue
                    }
                    vmPtr = NativeRandomX.createVm()
                    if (vmPtr == 0L) {
                        appendLog("Thread $threadIdx: Failed RandomX VM alloc")
                        delay(2_000)
                        continue
                    }
                    activeSeed = job.seedHashHex
                    if (threadIdx == 0) appendLog("RandomX cache ready for seed ${activeSeed.take(10)}...")
                }

                val startNonce = nonceCounter.getAndAdd(batchSize.toLong())
                val found = NativeRandomX.mineBatch(
                    vmPtr = vmPtr,
                    blobHex = job.blobHex,
                    targetHex = job.targetHex,
                    startNonce = startNonce,
                    batchSize = batchSize
                )
                hashCounter.addAndGet(batchSize.toLong())

                if (found != null) {
                    val parts = found.split(":")
                    if (parts.size == 2) {
                        appendLog("Found share! Nonce=${parts[0]}")
                        stratumClient?.submitShare(job.jobId, parts[0], parts[1])
                    }
                }
            }
        } finally {
            if (vmPtr != 0L) NativeRandomX.destroyVm(vmPtr)
        }
    }

    private fun stopMining() {
        miningSupervisorJob?.cancel()
        miningSupervisorJob = null
        stratumClient?.close()
        stratumClient = null
        currentJob.set(null)
        NativeRandomX.releaseAll()
        releaseWakeLock()
        _telemetry.update {
            it.copy(isMining = false, localHashrateHs = 0.0, statusMessage = "Stopped")
        }
    }

    private fun readBatteryStatus(): Pair<Float, Int> {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return (tempTenths / 10f) to ((level * 100) / scale.coerceAtLeast(1))
    }

    private fun appendLog(msg: String) {
        _telemetry.update { state ->
            state.copy(logs = (state.logs + msg).takeLast(80))
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CryptoEarnHub::MinerLock")
            .apply { acquire(4 * 60 * 60 * 1000L) }
    }

    private fun releaseWakeLock() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, "Crypto Mining Service", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("CryptoEarn Hub Miner")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        stopMining()
        serviceScope.cancel()
        super.onDestroy()
    }
}
