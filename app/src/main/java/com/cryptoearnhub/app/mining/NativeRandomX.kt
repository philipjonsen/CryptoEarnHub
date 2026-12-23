package com.cryptoearnhub.app.mining

import com.cryptoearnhub.app.BuildConfig

object NativeRandomX {
    private var loaded = false

    init {
        if (BuildConfig.MINING_ENABLED) {
            try {
                System.loadLibrary("native_miner")
                loaded = true
            } catch (_: UnsatisfiedLinkError) {
                loaded = false
            }
        }
    }

    fun isAvailable(): Boolean = BuildConfig.MINING_ENABLED && loaded

    external fun initSeed(seedHex: String): Boolean
    external fun createVm(): Long
    external fun destroyVm(vmPtr: Long)
    external fun mineBatch(
        vmPtr: Long,
        blobHex: String,
        targetHex: String,
        startNonce: Long,
        batchSize: Int
    ): String?

    external fun releaseAll()
}
