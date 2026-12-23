# Build verification

GitHub Actions run: https://github.com/philipjonsen/CryptoEarnHub/actions/runs/51459689156

## Status

- Unit tests and lint: green
- Debug APK assembly: green
- Native packaging verification: green

## APK native package checks

- `fullMiner`: `libnative_miner.so` present for `arm64-v8a` and `x86_64`.
- `playCompliant`: no `libnative_miner.so`, RandomX native library, or native mining `.so` entries.

## Downloaded artifacts

- `/tmp/opencode/cryptoearn-artifacts/fullMiner/debug/app-fullMiner-debug.apk`
- `/tmp/opencode/cryptoearn-artifacts/playCompliant/debug/app-playCompliant-debug.apk`

## GitHub release

- https://github.com/philipjonsen/CryptoEarnHub/releases/tag/v1.0.0-verified
