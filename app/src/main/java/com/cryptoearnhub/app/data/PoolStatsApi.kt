package com.cryptoearnhub.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

class PoolStatsApi(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchMinerStats(
        preset: MiningPoolPreset,
        walletAddress: String
    ): Result<PoolMinerStats> = withContext(Dispatchers.IO) {
        runCatching {
            require(walletAddress.length >= 90) { "Enter a valid Monero wallet address" }

            val url = when (preset.apiType) {
                PoolApiType.SUPPORT_XMR -> "https://www.supportxmr.com/api/miner/$walletAddress/stats"
                PoolApiType.MONERO_OCEAN -> "https://api.moneroocean.stream/miner/$walletAddress/stats"
            }

            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Pool API HTTP ${resp.code}")
                val raw = resp.body?.string() ?: error("Empty pool stats")
                val dto = json.decodeFromString<PoolStatsDto>(raw)
                PoolMinerStats(
                    poolHashrateHs = dto.hash,
                    validShares = dto.validShares,
                    invalidShares = dto.invalidShares,
                    amountDueXmr = dto.amtDue / 1_000_000_000_000.0,
                    amountPaidXmr = dto.amtPaid / 1_000_000_000_000.0,
                    txnCount = dto.txnCount,
                    lastUpdatedEpochSec = System.currentTimeMillis() / 1000L
                )
            }
        }
    }
}
