package com.cryptoearnhub.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cryptoearnhub.app.data.MinerLiveTelemetry
import com.cryptoearnhub.app.ui.AppUiState
import com.cryptoearnhub.app.ui.components.*
import com.cryptoearnhub.app.ui.theme.*

@Composable
fun DashboardScreen(
    uiState: AppUiState,
    telemetry: MinerLiveTelemetry,
    onRefresh: () -> Unit
) {
    val prices = uiState.prices
    val poolUsd = ((uiState.poolStats?.amountDueXmr ?: 0.0) + (uiState.poolStats?.amountPaidXmr ?: 0.0)) *
        (prices.xmrUsd ?: 0.0)
    val ethUsd = (uiState.staking.ethWalletBalance ?: 0.0) * (prices.ethUsd ?: 0.0)
    val stEthUsd = (uiState.staking.stEthWalletBalance ?: 0.0) * (prices.ethUsd ?: 0.0)
    val solUsd = (uiState.staking.solWalletBalance ?: 0.0) * (prices.solUsd ?: 0.0)
    val totalTrackedUsd = poolUsd + ethUsd + stEthUsd + solUsd

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CryptoEarn Hub", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Live On-Chain & Pool Telemetry", color = TextMuted, fontSize = 13.sp)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = ElectricCyan)
            }
        }

        FintechCard(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Verified Tracked Value", color = TextMuted, fontSize = 13.sp)
                LiveBadge(active = !uiState.isRefreshingAll, label = if (uiState.isRefreshingAll) "SYNCING" else "LIVE API")
            }
            Spacer(Modifier.height(6.dp))
            MonoMetricText(text = "$${"%.2f".format(totalTrackedUsd)}", sizeSp = 30)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Pool Pending (XMR)", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText("${"%.6f".format(uiState.poolStats?.amountDueXmr ?: 0.0)} XMR", EmeraldYield, 14)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Lido ETH Staking APR", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText(
                        uiState.staking.lidoEthAprPercent?.let { "${"%.2f".format(it)}%" } ?: "--",
                        ElectricCyan,
                        14
                    )
                }
            }
        }

        // Live Market Ticker Card
        FintechCard {
            Text("Live Market Spot (CoinGecko)", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(10.dp))
            PriceRow("Monero (XMR)", prices.xmrUsd, prices.xmr24hChange)
            PriceRow("Ethereum (ETH)", prices.ethUsd, prices.eth24hChange)
            PriceRow("Solana (SOL)", prices.solUsd, prices.sol24hChange)
            PriceRow("Bitcoin (BTC)", prices.btcUsd, prices.btc24hChange)
        }

        // Active Miner Summary
        FintechCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RandomX PoW Miner", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                LiveBadge(active = telemetry.isMining, label = if (telemetry.isMining) "HASHING" else "IDLE")
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Local Hashrate", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText("${"%.1f".format(telemetry.localHashrateHs)} H/s", ElectricCyan, 18)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Accepted Shares", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText("${telemetry.acceptedSharesSession}", EmeraldYield, 18)
                }
            }
        }
    }
}

@Composable
private fun PriceRow(name: String, price: Double?, change: Double?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = TextPrimary, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MonoMetricText(price?.let { "$${"%.2f".format(it)}" } ?: "--", TextPrimary, 14)
            val chgColor = when {
                change == null -> TextMuted
                change >= 0 -> EmeraldYield
                else -> CrimsonLoss
            }
            MonoMetricText(change?.let { "${if (it >= 0) "+" else ""}${"%.2f".format(it)}%" } ?: "--", chgColor, 13)
        }
    }
}
