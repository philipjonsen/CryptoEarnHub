package com.cryptoearnhub.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cryptoearnhub.app.data.*
import com.cryptoearnhub.app.mining.MiningForegroundService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class AppUiState(
    val xmrWallet: String = "",
    val ethWallet: String = "",
    val solWallet: String = "",
    val workerName: String = "android-phone",
    val selectedPool: MiningPoolPreset = MiningPoolPreset.SUPPORT_XMR,
    val cpuThreads: Int = 2,
    val maxTempC: Float = 42f,
    val prices: MarketPrices = MarketPrices(),
    val poolStats: PoolMinerStats? = null,
    val poolStatsError: String? = null,
    val staking: StakingLiveMetrics = StakingLiveMetrics(),
    val lnurlInfo: LnurlWithdrawInfo? = null,
    val lnurlStatus: String? = null,
    val isRefreshingAll: Boolean = false
)

class CryptoEarnViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("crypto_earn_prefs", Context.MODE_PRIVATE)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val priceRepo = MarketPriceRepository(httpClient)
    private val poolApi = PoolStatsApi(httpClient)
    private val stakingRepo = OnChainStakingRepository(httpClient)
    private val lnurlClient = LnurlClient(httpClient)

    val minerTelemetry: StateFlow<MinerLiveTelemetry> = MiningForegroundService.telemetry

    private val _uiState = MutableStateFlow(
        AppUiState(
            xmrWallet = prefs.getString("xmr_wallet", "") ?: "",
            ethWallet = prefs.getString("eth_wallet", "") ?: "",
            solWallet = prefs.getString("sol_wallet", "") ?: "",
            workerName = prefs.getString("worker_name", "android-phone") ?: "android-phone",
            selectedPool = runCatching {
                MiningPoolPreset.valueOf(prefs.getString("pool", MiningPoolPreset.SUPPORT_XMR.name)!!)
            }.getOrDefault(MiningPoolPreset.SUPPORT_XMR),
            cpuThreads = prefs.getInt("threads", 2),
            maxTempC = prefs.getFloat("max_temp", 42f)
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        refreshAllLive()
        // Auto-refresh pool + prices every 45s while app is open
        viewModelScope.launch {
            while (true) {
                delay(45_000)
                refreshAllLive()
            }
        }
    }

    fun refreshAllLive() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingAll = true) }
            val state = _uiState.value

            priceRepo.fetchLivePrices().onSuccess { prices ->
                _uiState.update { it.copy(prices = prices) }
            }

            if (state.xmrWallet.length >= 90) {
                poolApi.fetchMinerStats(state.selectedPool, state.xmrWallet)
                    .onSuccess { stats ->
                        _uiState.update { it.copy(poolStats = stats, poolStatsError = null) }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(poolStatsError = err.message) }
                    }
            }

            val stakingMetrics = stakingRepo.fetchLiveStakingMetrics(state.ethWallet, state.solWallet)
            _uiState.update { it.copy(staking = stakingMetrics, isRefreshingAll = false) }
        }
    }

    fun saveSettings(
        xmrWallet: String,
        ethWallet: String,
        solWallet: String,
        worker: String,
        pool: MiningPoolPreset,
        threads: Int,
        maxTemp: Float
    ) {
        prefs.edit()
            .putString("xmr_wallet", xmrWallet.trim())
            .putString("eth_wallet", ethWallet.trim())
            .putString("sol_wallet", solWallet.trim())
            .putString("worker_name", worker.trim())
            .putString("pool", pool.name)
            .putInt("threads", threads)
            .putFloat("max_temp", maxTemp)
            .apply()

        _uiState.update {
            it.copy(
                xmrWallet = xmrWallet.trim(),
                ethWallet = ethWallet.trim(),
                solWallet = solWallet.trim(),
                workerName = worker.trim(),
                selectedPool = pool,
                cpuThreads = threads,
                maxTempC = maxTemp
            )
        }
        refreshAllLive()
    }

    fun toggleMining() {
        val ctx = getApplication<Application>()
        if (minerTelemetry.value.isMining) {
            val stopIntent = Intent(ctx, MiningForegroundService::class.java).apply {
                action = MiningForegroundService.ACTION_STOP
            }
            ctx.startService(stopIntent)
        } else {
            val st = _uiState.value
            if (st.xmrWallet.length < 90) return
            val startIntent = Intent(ctx, MiningForegroundService::class.java).apply {
                action = MiningForegroundService.ACTION_START
                putExtra(MiningForegroundService.EXTRA_WALLET, st.xmrWallet)
                putExtra(MiningForegroundService.EXTRA_WORKER, st.workerName)
                putExtra(MiningForegroundService.EXTRA_POOL, st.selectedPool.name)
                putExtra(MiningForegroundService.EXTRA_THREADS, st.cpuThreads)
                putExtra(MiningForegroundService.EXTRA_MAX_TEMP_C, st.maxTempC)
            }
            ContextCompat.startForegroundService(ctx, startIntent)
        }
    }

    fun inspectLnurl(rawLnurl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(lnurlStatus = "Querying LNURL server...") }
            lnurlClient.inspectLnurl(rawLnurl)
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(
                            lnurlInfo = info,
                            lnurlStatus = "Ready: ${info.minWithdrawableMsat / 1000}–${info.maxWithdrawableMsat / 1000} sats available"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(lnurlInfo = null, lnurlStatus = "Error: ${err.message}") }
                }
        }
    }

    fun claimLnurlWithdraw(invoice: String) {
        val info = _uiState.value.lnurlInfo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(lnurlStatus = "Submitting invoice to Lightning node...") }
            lnurlClient.submitWithdrawInvoice(info, invoice)
                .onSuccess { msg -> _uiState.update { it.copy(lnurlStatus = msg, lnurlInfo = null) } }
                .onFailure { err -> _uiState.update { it.copy(lnurlStatus = "Failed: ${err.message}") } }
        }
    }
}
