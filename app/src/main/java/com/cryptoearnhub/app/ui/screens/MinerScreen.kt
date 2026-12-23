package com.cryptoearnhub.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cryptoearnhub.app.BuildConfig
import com.cryptoearnhub.app.data.MinerLiveTelemetry
import com.cryptoearnhub.app.ui.AppUiState
import com.cryptoearnhub.app.ui.components.*
import com.cryptoearnhub.app.ui.theme.*

@Composable
fun MinerScreen(
    uiState: AppUiState,
    telemetry: MinerLiveTelemetry,
    onToggleMining: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("RandomX Stratum Miner", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${uiState.selectedPool.displayName} • ${uiState.cpuThreads} Threads", color = TextMuted, fontSize = 12.sp)
            }
            LiveBadge(active = telemetry.isMining, label = if (telemetry.isMining) "ACTIVE" else "STOPPED")
        }

        if (!BuildConfig.MINING_ENABLED) {
            FintechCard(borderColor = AmberAlert) {
                Text("Play-Compliant Build Active", color = AmberAlert, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "On-device PoW mining is disabled in the playCompliant flavor to comply with Google Play policy. Build the 'fullMiner' flavor for direct APK RandomX mining.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            }
        } else if (uiState.xmrWallet.length < 90) {
            FintechCard(borderColor = AmberAlert) {
                Text("Monero Wallet Required", color = AmberAlert, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Configure your real XMR payout address in Settings before starting.", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenSettings) { Text("Configure Wallet") }
            }
        }

        // Live Hashrate + Sparkline
        FintechCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Live Hashrate", color = TextMuted, fontSize = 12.sp)
                    MonoMetricText("${"%.1f".format(telemetry.localHashrateHs)} H/s", ElectricCyan, 26)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Device Guard", color = TextMuted, fontSize = 12.sp)
                    val tempColor = if (telemetry.batteryTempC > 39f) AmberAlert else EmeraldYield
                    MonoMetricText("${"%.1f".format(telemetry.batteryTempC)}°C • ${telemetry.batteryPercent}%", tempColor, 15)
                }
            }
            Spacer(Modifier.height(10.dp))
            HashrateSparkline(points = telemetry.hashrateHistory)
            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onToggleMining,
                enabled = BuildConfig.MINING_ENABLED && uiState.xmrWallet.length >= 90,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (telemetry.isMining) CrimsonLoss else ElectricCyan,
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(if (telemetry.isMining) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (telemetry.isMining) "STOP MINING" else "START REAL STRATUM MINING",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Pool-Verified Stats
        FintechCard {
            Text("Pool-Verified Ledger (${uiState.selectedPool.displayName})", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Unpaid Balance", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText("${"%.6f".format(uiState.poolStats?.amountDueXmr ?: 0.0)} XMR", EmeraldYield, 15)
                }
                Column {
                    Text("Total Paid", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText("${"%.6f".format(uiState.poolStats?.amountPaidXmr ?: 0.0)} XMR", TextPrimary, 15)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Pool Valid Shares", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText("${uiState.poolStats?.validShares ?: 0}", ElectricCyan, 15)
                }
            }
            uiState.poolStatsError?.let {
                Spacer(Modifier.height(4.dp))
                Text("Pool API note: $it", color = AmberAlert, fontSize = 11.sp)
            }
        }

        // Live Stratum Console
        FintechCard(modifier = Modifier.weight(1f)) {
            Text("Stratum JSON-RPC Console", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .padding(10.dp)
            ) {
                items(telemetry.logs.reversed()) { line ->
                    Text(
                        text = line,
                        color = EmeraldYield,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}
