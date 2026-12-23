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
import com.cryptoearnhub.app.ui.AppUiState
import com.cryptoearnhub.app.ui.components.FintechCard
import com.cryptoearnhub.app.ui.components.MonoMetricText
import com.cryptoearnhub.app.ui.theme.*

@Composable
fun RewardsScreen(
    uiState: AppUiState,
    onInspectLnurl: (String) -> Unit,
    onClaimWithdraw: (String) -> Unit
) {
    var lnurlInput by remember { mutableStateOf("") }
    var bolt11Input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Bitcoin Lightning Payouts", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Claim real satoshis over LNURL-withdraw (LUD-03) from Lightning faucets, games, or micro-task backends.", color = TextMuted, fontSize = 13.sp)

        FintechCard {
            Text("Step 1: Verify LNURL-Withdraw Voucher", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = lnurlInput,
                onValueChange = { lnurlInput = it },
                label = { Text("Paste lnurl1... or https:// LNURL") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onInspectLnurl(lnurlInput) },
                enabled = lnurlInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg)
            ) {
                Text("Verify Available Sats Online", fontWeight = FontWeight.Bold)
            }

            uiState.lnurlStatus?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = AmberAlert, fontSize = 13.sp)
            }
        }

        uiState.lnurlInfo?.let { info ->
            FintechCard(borderColor = EmeraldYield) {
                Text(info.defaultDescription, color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                MonoMetricText("${info.maxWithdrawableMsat / 1000} sats claimable", EmeraldYield, 18)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bolt11Input,
                    onValueChange = { bolt11Input = it },
                    label = { Text("Your BOLT11 Invoice (lnbc...)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onClaimWithdraw(bolt11Input) },
                    enabled = bolt11Input.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldYield, contentColor = ObsidianBg)
                ) {
                    Text("Withdraw Real Sats Now", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
