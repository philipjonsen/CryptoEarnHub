package com.cryptoearnhub.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

class MarketPriceRepository(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLivePrices(): Result<MarketPrices> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.coingecko.com/api/v3/simple/price" +
                "?ids=monero,ethereum,solana,bitcoin" +
                "&vs_currencies=usd&include_24hr_change=true"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("CoinGecko HTTP ${resp.code}")
                val body = resp.body?.string() ?: error("Empty price response")
                val root = json.parseToJsonElement(body).jsonObject

                fun price(id: String) = root[id]?.jsonObject?.get("usd")?.jsonPrimitive?.doubleOrNull
                fun change(id: String) = root[id]?.jsonObject?.get("usd_24h_change")?.jsonPrimitive?.doubleOrNull

                MarketPrices(
                    xmrUsd = price("monero"),
                    xmr24hChange = change("monero"),
                    ethUsd = price("ethereum"),
                    eth24hChange = change("ethereum"),
                    solUsd = price("solana"),
                    sol24hChange = change("solana"),
                    btcUsd = price("bitcoin"),
                    btc24hChange = change("bitcoin")
                )
            }
        }
    }
}
