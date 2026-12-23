# CryptoEarn Hub

CryptoEarn Hub is a dark, Material 3 Android app for monitoring and earning through real, live crypto systems:

- **Monero RandomX mining** over a Stratum connection
- **Live pool balances and shares** from pool APIs
- **Live Ethereum and Solana staking balances** through public RPC nodes
- **Bitcoin Lightning LNURL-withdraw payouts** using LUD-03
- **Live market prices** from CoinGecko

The app uses no simulated balances, fake transactions, mock timers, or dummy earnings. Values shown by the app come from real networking, native computation, or public endpoints.

## Product flavors

### `fullMiner`

The **fullMiner** build includes the native `libnative_miner.so` library and supports on-device RandomX mining in the Mine screen.

Use this flavor for:

- Direct APK distribution
- Personal sideloading
- Live testing on a compatible Android device

This flavor is **not intended for Google Play distribution** because Play Store cryptocurrency policy does not permit apps that mine cryptocurrency on-device.

### `playCompliant`

The **playCompliant** build contains no native miner library and does not perform on-device mining.

It still includes:

- Live staking metrics
- Live wallet balance lookup
- LNURL-withdraw handling
- Live market prices
- Pool and dashboard data

Use this flavor for platforms that prohibit on-device cryptocurrency mining. The Mine screen is disabled through `BuildConfig.MINING_ENABLED = false`.

## How it works

1. **Settings** stores a real Monero payout address, Ethereum address, Solana address, worker name, pool, thread count, and thermal limit.
2. **Full miner** connects to the selected Monero Stratum pool over TCP/TLS.
3. The native RandomX engine initializes a cache and one VM per worker thread.
4. Workers create real RandomX hashes, compare them with the Stratum target, and submit valid shares with stale-job protection.
5. Pool APIs report live unpaid balances, paid totals, and share counts.
6. Staking screens read public Ethereum and Solana RPC endpoints.
7. LNURL screens decode a real LNURL-withdraw voucher, inspect its HTTPS callback, and submit a real BOLT11 invoice.

## Run locally

### Android Studio

Requirements:

- Android Studio with SDK 35
- Android NDK
- CMake 3.22.1 or newer
- JDK 17
- Internet access for Gradle and native dependencies

Open the repository as a Gradle project, then select one of these build variants:

- `fullMinerDebug`
- `playCompliantDebug`

Run:

```bash
./gradlew assembleFullMinerDebug
./gradlew assemblePlayCompliantDebug
./gradlew testFullMinerDebugUnitTest
./gradlew testPlayCompliantDebugUnitTest
./gradlew lintFullMinerDebug
```

Generated debug APKs:

```text
app/build/outputs/apk/fullMiner/debug/app-fullMiner-debug.apk
app/build/outputs/apk/playCompliant/debug/app-playCompliant-debug.apk
```

## Live test prerequisites

- A real Monero wallet address for mining payouts
- A real public Ethereum `0x...` address for ETH/stETH balance checks
- A real public Solana address
- A live LNURL-withdraw voucher and BOLT11 Lightning invoice for payout testing

Mining also requires a network connection, compatible ARM64 or x86_64 device support, and adequate temperature/battery conditions. The app includes thermal and battery guards, but mining can still increase heat and power consumption.

## Security and privacy

- Public addresses are public data, but they are stored locally on the device.
- The app does not request private keys or seed phrases.
- Staking actions open external official or wallet dApps; the app does not sign or broadcast those transactions itself.
- LNURL-withdraw callbacks and BOLT11 invoices are sent directly to the selected LNURL server and Lightning callback.
- Network endpoints use HTTPS/TLS where supported; Stratum pool TLS is negotiated with the Android SSL socket implementation.

## Current verification

The latest GitHub Actions verification run is:

- https://github.com/philipjonsen/CryptoEarnHub/actions/runs/51459689156

Verified APK packaging:

- `fullMiner` contains `libnative_miner.so` for `arm64-v8a` and `x86_64`
- `playCompliant` contains no native mining or RandomX `.so` library

## Downloads

The latest verified debug APKs are published at:

- https://github.com/philipjonsen/CryptoEarnHub/releases/tag/v1.0.0-verified

Choose `fullMiner` for direct Android sideloading and native RandomX mining. Choose `playCompliant` for distribution on platforms that prohibit on-device mining.

## GitHub Actions

The `Android verification` workflow is manually runnable from **Actions → Android verification → Run workflow**.

It verifies unit tests, lint, both APK variants, and native library separation, then uploads both APKs as workflow artifacts.
