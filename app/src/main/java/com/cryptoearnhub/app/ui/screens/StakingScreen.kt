package com.cryptoearnhub.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cryptoearnhub.app.ui.AppUiState
import com.cryptoearnhub.app.ui.components.*
import com.cryptoearnhub.app.ui.theme.*

@Composable
fun StakingScreen(uiState: AppUiState, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val staking = uiState.staking

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Non-Custodial Staking Yield", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Direct smart-contract yield without giving up your keys.", color = TextMuted, fontSize = 13.sp)

        // Ethereum Lido Liquid Staking
        FintechCard(borderColor = ElectricCyan.copy(alpha = 0.4f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ethereum Liquid Staking (Lido)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                LiveBadge(active = staking.lidoEthAprPercent != null, label = "ON-CHAIN")
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("7-Day SMA APR", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText(
                        staking.lidoEthAprPercent?.let { "${"%.2f".format(it)}%" } ?: "--",
                        EmeraldYield,
                        22
                    )
                }
                Column {
                    Text("ETH Balance", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText(staking.ethWalletBalance?.let { "${"%.4f".format(it)}" } ?: "--", TextPrimary, 16)
                }
                Column {
                    Text("stETH Earning", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText(staking.stEthWalletBalance?.let { "${"%.4f".format(it)}" } ?: "--", ElectricCyan, 16)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://stake.lido.fi")))
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg)
            ) {
                Text("Stake ETH via WalletConnect / Browser", fontWeight = FontWeight.Bold)
            }
        }

        // Solana Native Staking
        FintechCard(borderColor = EmeraldYield.copy(alpha = 0.4f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Solana Validator Delegation", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                LiveBadge(active = staking.solCurrentEpoch != null, label = "EPOCH ${staking.solCurrentEpoch ?: "--"}")
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SOL Balance", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText(staking.solWalletBalance?.let { "${"%.4f".format(it)} SOL" } ?: "--", TextPrimary, 18)
                }
                Column {
                    Text("Min Delegation", color = TextMuted, fontSize = 11.sp)
                    MonoMetricText(
                        staking.solMinStakeDelegationSol?.let { "${"%.4f".format(it)} SOL" } ?: "--",
                        EmeraldYield,
                        18
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://phantom.app/ul/browse/https://marinade.finance/app")))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Delegate SOL in Phantom / Marinade", color = EmeraldYield)
            }
        }

        if (uiState.ethWallet.isBlank() && uiState.solWallet.isBlank()) {
            FintechCard {
                Text("Add your public ETH (0x...) or SOL address in Settings to monitor live on-chain balances and staking rewards.", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onOpenSettings) { Text("Go to Settings") }
            }
        }
    }
}
