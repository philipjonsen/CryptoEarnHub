package com.cryptoearnhub.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class LnurlClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun inspectLnurl(rawInput: String): Result<LnurlWithdrawInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawInput.trim()
            val resolvedUrl = when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.lowercase().startsWith("lnurl1") -> decodeBech32Lnurl(trimmed)
                trimmed.lowercase().startsWith("lightning:lnurl1") ->
                    decodeBech32Lnurl(trimmed.substringAfter(":"))
                else -> error("Provide an lnurl1... Bech32 string or https:// LNURL endpoint")
            }

            val req = Request.Builder().url(resolvedUrl).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("LNURL HTTP ${resp.code}")
                val obj = json.parseToJsonElement(resp.body?.string() ?: error("Empty")).jsonObject
                if (obj["status"]?.jsonPrimitive?.content == "ERROR") {
                    error(obj["reason"]?.jsonPrimitive?.content ?: "LNURL error")
                }
                val tag = obj["tag"]?.jsonPrimitive?.content
                require(tag == "withdrawRequest") { "Not a withdrawRequest LNURL (tag=$tag)" }

                LnurlWithdrawInfo(
                    callbackUrl = obj["callback"]?.jsonPrimitive?.content ?: error("Missing callback"),
                    k1 = obj["k1"]?.jsonPrimitive?.content ?: error("Missing k1"),
                    minWithdrawableMsat = obj["minWithdrawable"]?.jsonPrimitive?.longOrNull ?: 0L,
                    maxWithdrawableMsat = obj["maxWithdrawable"]?.jsonPrimitive?.longOrNull ?: 0L,
                    defaultDescription = obj["defaultDescription"]?.jsonPrimitive?.content ?: "LNURL Withdraw"
                )
            }
        }
    }

    suspend fun submitWithdrawInvoice(
        info: LnurlWithdrawInfo,
        bolt11Invoice: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanInvoice = bolt11Invoice.trim().removePrefix("lightning:")
            require(cleanInvoice.lowercase().startsWith("lnbc") || cleanInvoice.lowercase().startsWith("lntb")) {
                "Invalid BOLT11 Lightning invoice"
            }

            val url = info.callbackUrl.toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("k1", info.k1)
                ?.addQueryParameter("pr", cleanInvoice)
                ?.build() ?: error("Invalid callback URL")

            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (!resp.isSuccessful) error("Callback HTTP ${resp.code}: $body")
                val obj = json.parseToJsonElement(body).jsonObject
                val status = obj["status"]?.jsonPrimitive?.content
                if (status != "OK") {
                    error(obj["reason"]?.jsonPrimitive?.content ?: "Withdraw rejected")
                }
                "Lightning payout accepted by LNURL server"
            }
        }
    }

    private fun decodeBech32Lnurl(bech32: String): String {
        val charset = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
        val lower = bech32.lowercase()
        val sep = lower.lastIndexOf('1')
        require(sep > 0 && sep + 7 <= lower.length) { "Malformed Bech32 LNURL" }

        val dataPart = lower.substring(sep + 1, lower.length - 6)
        val values = dataPart.map { ch ->
            val idx = charset.indexOf(ch)
            require(idx >= 0) { "Invalid Bech32 character" }
            idx
        }

        // Convert 5-bit groups to 8-bit bytes
        var acc = 0
        var bits = 0
        val out = ArrayList<Byte>()
        for (v in values) {
            acc = (acc shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.add(((acc shr bits) and 0xFF).toByte())
            }
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }
}
