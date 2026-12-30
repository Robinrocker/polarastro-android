# PolarAstro

[![CI](https://github.com/Robinrocker/polarastro-android/actions/workflows/ci.yml/badge.svg)](https://github.com/Robinrocker/polarastro-android/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Robinrocker/polarastro-android)](https://github.com/Robinrocker/polarastro-android/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

> Offline night-vision red astronomy polar alignment reticle, compass/tilt assist, Sun/Moon/Milky Way ephemeris & NPF calculator
>
> 暗夜红光天文极轴校准仪、罗盘/仰角寻星辅助、离线日月银河星历与 NPF 星空计算器（Rust + Jetpack Compose）

## Screenshot / 真机实拍

<p align="center">
  <img src="docs/screenshot.png" alt="PolarAstro Screenshot" width="320" />
</p>
## Highlights / 核心特性

- **Polar Alignment Reticle**: Precession-corrected Polaris & Sigma Octantis hour-angle and 12h clock dial (normal & inverted polar scope).
- **v0.2.0 Compass & Tilt Assist**: Offline GeomagneticField true-north declination correction + dual mounting modes (flat on mount / upright aim).
- **Offline Ephemeris & NPF Calc**: Sun/Moon/Sgr A* altitude & azimuth, moon phase, astronomical twilight countdown, NPF/500/hyperfocal/FOV.
- **Night-Vision Red OLED UI & 2.18 MB APK**: Protects dark adaptation in the field.

## Download / 下载安装

Download the signed, R8-minified `arm64-v8a` APK directly from **[Releases](https://github.com/Robinrocker/polarastro-android/releases/latest)** (Android 10+ / API 29+).

## Architecture / 架构说明

- `rust-core/` — Pure Rust computation/DSP/crypto engine compiled to `arm64-v8a` JNI library (`libpolarastro_core.so`) with host unit tests (`cargo test`).
- `android-app/` — Native Android Jetpack Compose + Material 3 UI with automatic Demo Mode fallback when the native `.so` is absent.
- `CONTRACT.md` — Shared JNI method signatures and binary/JSON data layout.
- `scripts/` — Cross-compilation helper script for `aarch64-linux-android`.

## Build from Source / 从源码构建

`ash
# 1. Test Rust core
cd rust-core && cargo test

# 2. Cross-compile arm64-v8a .so (requires Android NDK & aarch64-linux-android target)
rustup target add aarch64-linux-android
cargo ndk -t arm64-v8a -o ../android-app/app/src/main/jniLibs build --release

# 3. Build Android APK
cd ../android-app
./gradlew :app:testDebugUnitTest :app:assembleRelease
`

## License

MIT License — see [LICENSE](LICENSE).