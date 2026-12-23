package com.cryptoearnhub.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cryptoearnhub.app.data.MiningPoolPreset
import com.cryptoearnhub.app.ui.AppUiState
import com.cryptoearnhub.app.ui.components.FintechCard
import com.cryptoearnhub.app.ui.theme.*

@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onSave: (
        xmr: String,
        eth: String,
        sol: String,
        worker: String,
        pool: MiningPoolPreset,
        threads: Int,
        maxTemp: Float
    ) -> Unit
) {
    var xmr by remember(uiState.xmrWallet) { mutableStateOf(uiState.xmrWallet) }
    var eth by remember(uiState.ethWallet) { mutableStateOf(uiState.ethWallet) }
    var sol by remember(uiState.solWallet) { mutableStateOf(uiState.solWallet) }
    var worker by remember(uiState.workerName) { mutableStateOf(uiState.workerName) }
    var pool by remember(uiState.selectedPool) { mutableStateOf(uiState.selectedPool) }
    var threads by remember(uiState.cpuThreads) { mutableFloatStateOf(uiState.cpuThreads.toFloat()) }
    var maxTemp by remember(uiState.maxTempC) { mutableFloatStateOf(uiState.maxTempC) }
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Wallets & Hardware Guard", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        FintechCard {
            OutlinedTextField(
                value = xmr,
                onValueChange = { xmr = it; savedBanner = false },
                label = { Text("Monero (XMR) Payout Address") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = eth,
                onValueChange = { eth = it; savedBanner = false },
                label = { Text("Ethereum Public Address (0x...)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = sol,
                onValueChange = { sol = it; savedBanner = false },
                label = { Text("Solana Public Address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = worker,
                onValueChange = { worker = it; savedBanner = false },
                label = { Text("Mining Worker Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        FintechCard {
            Text("Pool Selection", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiningPoolPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = pool == preset,
                        onClick = { pool = preset; savedBanner = false },
                        label = { Text(preset.displayName, fontSize = 12.sp) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("CPU Mining Threads: ${threads.toInt()}", color = TextPrimary, fontSize = 14.sp)
            Slider(
                value = threads,
                onValueChange = { threads = it; savedBanner = false },
                valueRange = 1f..6f,
                steps = 4
            )
            Text("Thermal Auto-Stop Limit: ${maxTemp.toInt()}°C", color = TextPrimary, fontSize = 14.sp)
            Slider(
                value = maxTemp,
                onValueChange = { maxTemp = it; savedBanner = false },
                valueRange = 36f..48f,
                steps = 11
            )
        }

        Button(
            onClick = {
                onSave(xmr, eth, sol, worker, pool, threads.toInt(), maxTemp)
                savedBanner = true
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg)
        ) {
            Text("SAVE & SYNC LIVE DATA", fontWeight = FontWeight.Bold)
        }

        if (savedBanner) {
            Text("Saved. Refreshing live balances and pool stats...", color = EmeraldYield, fontSize = 13.sp)
        }
    }
}
