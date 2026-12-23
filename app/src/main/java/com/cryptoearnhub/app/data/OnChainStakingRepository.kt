package com.cryptoearnhub.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.math.BigInteger

class OnChainStakingRepository(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json".toMediaType()

    private val ethRpcUrl = "https://ethereum-rpc.publicnode.com"
    private val solRpcUrl = "https://api.mainnet-beta.solana.com"
    private val lidoStEthContract = "0xae7ab96520DE3A18E5e111B5EaAb095312D7fE84"

    suspend fun fetchLiveStakingMetrics(
        ethAddress: String?,
        solAddress: String?
    ): StakingLiveMetrics = withContext(Dispatchers.IO) {
        val lidoApr = runCatching { fetchLidoApr() }.getOrNull()
        val solEpoch = runCatching { fetchSolanaEpoch() }.getOrNull()
        val solMinStake = runCatching { fetchSolanaMinDelegation() }.getOrNull()

        val ethBal = if (!ethAddress.isNullOrBlank() && ethAddress.startsWith("0x") && ethAddress.length == 42) {
            runCatching { fetchEthBalance(ethAddress) }.getOrNull()
        } else null

        val stEthBal = if (!ethAddress.isNullOrBlank() && ethAddress.startsWith("0x") && ethAddress.length == 42) {
            runCatching { fetchStEthBalance(ethAddress) }.getOrNull()
        } else null

        val solBal = if (!solAddress.isNullOrBlank() && solAddress.length in 32..44) {
            runCatching { fetchSolBalance(solAddress) }.getOrNull()
        } else null

        StakingLiveMetrics(
            lidoEthAprPercent = lidoApr,
            ethWalletBalance = ethBal,
            stEthWalletBalance = stEthBal,
            solWalletBalance = solBal,
            solMinStakeDelegationSol = solMinStake,
            solCurrentEpoch = solEpoch,
            isLoading = false
        )
    }

    private fun fetchLidoApr(): Double? {
        val req = Request.Builder()
            .url("https://eth-api.lido.fi/v1/protocol/steth/apr/sma")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            return root["data"]?.jsonObject?.get("smaApr")?.jsonPrimitive?.doubleOrNull
        }
    }

    private fun fetchEthBalance(address: String): Double? {
        val payload = """{"jsonrpc":"2.0","id":1,"method":"eth_getBalance","params":["$address","latest"]}"""
        val resHex = postRpcResultString(ethRpcUrl, payload) ?: return null
        val wei = BigInteger(resHex.removePrefix("0x"), 16)
        return wei.toBigDecimal().divide(1e18.toBigDecimal()).toDouble()
    }

    private fun fetchStEthBalance(address: String): Double? {
        // ERC-20 balanceOf(address) selector = 0x70a08231
        val padded = address.removePrefix("0x").lowercase().padStart(64, '0')
        val data = "0x70a08231$padded"
        val payload = """{"jsonrpc":"2.0","id":2,"method":"eth_call","params":[{"to":"$lidoStEthContract","data":"$data"},"latest"]}"""
        val resHex = postRpcResultString(ethRpcUrl, payload) ?: return null
        val clean = resHex.removePrefix("0x").ifEmpty { "0" }
        val wei = BigInteger(clean, 16)
        return wei.toBigDecimal().divide(1e18.toBigDecimal()).toDouble()
    }

    private fun fetchSolBalance(address: String): Double? {
        val payload = """{"jsonrpc":"2.0","id":1,"method":"getBalance","params":["$address"]}"""
        val req = Request.Builder().url(solRpcUrl).post(payload.toRequestBody(jsonMedia)).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            val lamports = root["result"]?.jsonObject?.get("value")?.jsonPrimitive?.longOrNull ?: return null
            return lamports / 1_000_000_000.0
        }
    }

    private fun fetchSolanaMinDelegation(): Double? {
        val payload = """{"jsonrpc":"2.0","id":2,"method":"getStakeMinimumDelegation","params":[]}"""
        val req = Request.Builder().url(solRpcUrl).post(payload.toRequestBody(jsonMedia)).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            val lamports = root["result"]?.jsonObject?.get("value")?.jsonPrimitive?.longOrNull ?: return null
            return lamports / 1_000_000_000.0
        }
    }

    private fun fetchSolanaEpoch(): Long? {
        val payload = """{"jsonrpc":"2.0","id":3,"method":"getEpochInfo","params":[]}"""
        val req = Request.Builder().url(solRpcUrl).post(payload.toRequestBody(jsonMedia)).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            return root["result"]?.jsonObject?.get("epoch")?.jsonPrimitive?.longOrNull
        }
    }

    private fun postRpcResultString(url: String, payload: String): String? {
        val req = Request.Builder().url(url).post(payload.toRequestBody(jsonMedia)).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            return root["result"]?.jsonPrimitive?.content
        }
    }
}
