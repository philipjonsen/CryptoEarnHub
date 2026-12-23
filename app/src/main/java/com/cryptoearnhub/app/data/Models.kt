package com.cryptoearnhub.app.data

import kotlinx.serialization.Serializable

enum class MiningPoolPreset(
    val displayName: String,
    val host: String,
    val port: Int,
    val useTls: Boolean,
    val apiType: PoolApiType
) {
    SUPPORT_XMR(
        displayName = "SupportXMR (TLS)",
        host = "pool.supportxmr.com",
        port = 443,
        useTls = true,
        apiType = PoolApiType.SUPPORT_XMR
    ),
    MONERO_OCEAN(
        displayName = "MoneroOcean (TLS)",
        host = "gulf.moneroocean.stream",
        port = 20128,
        useTls = true,
        apiType = PoolApiType.MONERO_OCEAN
    )
}

enum class PoolApiType { SUPPORT_XMR, MONERO_OCEAN }

data class StratumJob(
    val sessionId: String,
    val jobId: String,
    val blobHex: String,
    val targetHex: String,
    val seedHashHex: String,
    val height: Long
)

data class PoolMinerStats(
    val poolHashrateHs: Double = 0.0,
    val validShares: Long = 0L,
    val invalidShares: Long = 0L,
    val amountDueXmr: Double = 0.0,
    val amountPaidXmr: Double = 0.0,
    val txnCount: Long = 0L,
    val lastUpdatedEpochSec: Long = 0L
)

data class MarketPrices(
    val xmrUsd: Double? = null,
    val xmr24hChange: Double? = null,
    val ethUsd: Double? = null,
    val eth24hChange: Double? = null,
    val solUsd: Double? = null,
    val sol24hChange: Double? = null,
    val btcUsd: Double? = null,
    val btc24hChange: Double? = null
)

data class StakingLiveMetrics(
    val lidoEthAprPercent: Double? = null,
    val ethWalletBalance: Double? = null,
    val stEthWalletBalance: Double? = null,
    val solWalletBalance: Double? = null,
    val solMinStakeDelegationSol: Double? = null,
    val solCurrentEpoch: Long? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class LnurlWithdrawInfo(
    val callbackUrl: String,
    val k1: String,
    val minWithdrawableMsat: Long,
    val maxWithdrawableMsat: Long,
    val defaultDescription: String
)

@Serializable
data class PoolStatsDto(
    val hash: Double = 0.0,
    val totalHashes: Long = 0L,
    val validShares: Long = 0L,
    val invalidShares: Long = 0L,
    val amtPaid: Long = 0L,
    val amtDue: Long = 0L,
    val txnCount: Long = 0L
)

data class MinerLiveTelemetry(
    val isMining: Boolean = false,
    val statusMessage: String = "Idle",
    val localHashrateHs: Double = 0.0,
    val hashrateHistory: List<Float> = emptyList(),
    val acceptedSharesSession: Long = 0L,
    val rejectedSharesSession: Long = 0L,
    val currentJobHeight: Long = 0L,
    val batteryTempC: Float = 0f,
    val batteryPercent: Int = 100,
    val logs: List<String> = emptyList()
)
