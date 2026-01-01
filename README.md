# XMR Miner Pro (Android)

A high-performance, premium Monero (XMR) and Ravencoin (RVN) mining application for Android. Built with Jetpack Compose and designed for maximum transparency, safety, and efficiency.

![Dashboard Preview](app/src/main/res/drawable/app_icon.png)

## 🚀 Key Features

- **Multi-Coin Support**: High-efficiency mining for Monero (RandomX) and Ravencoin (KAWPOW).
- **Premium Design**: Modern "High-Tech" aesthetic with Glassmorphism, gradients, and micro-animations.
- **Smart Safety**: 
  - Real-time CPU temperature monitoring.
  - Battery health protection (Mine only when charging, min battery levels).
  - Thermal-aware performance profiles (Safe, Performance, Custom).
- **Earnings Estimator**: Live fiat conversion and daily/monthly profit projections.
- **Pool Presets**: Easy setup for SupportXMR, MoneroOcean, P2Pool, and more.
- **Transparent Fee Model**: Built-in 2% developer fee to support ongoing development (XMR Miner Pro model).

## 🛠️ Tech Stack

- **UI**: Jetpack Compose (Material 3)
- **Concurrency**: Kotlin Coroutines & Flows
- **Local Database**: Android DataStore
- **API**: CoinGecko (Pricing Data)
- **Protocol**: Stratum Client (Simplified Implementation)

## 💡 Fee Transparency

To support the continued development of XMR Miner Pro, this app includes a **2% mechanical developer fee**. 
- For every 50 accepted shares, 1 share is submitted to the developer wallet.
- All stats (User vs Dev shares) are visible in real-time on your dashboard.
- This ensures $0 cost for entry while maintaining high-quality software.

## 📦 Installation

This app is currently distributed as an **open-source APK** for maximum versatility and $0 cost.

1. Download the latest `.apk` from the [Releases](https://github.com/electricplasma/XMRMinerPro/releases) page.
2. Enable "Install from unknown sources" on your Android device.
3. Install and start mining in seconds.

## ⚠️ Disclaimer

- Mining on mobile devices can cause heat. Always monitor your device temperature.
- Use the **Safe Performance Profile** if you are unsure about your device's thermal limits.
- The developers are not responsible for any hardware damage or battery degradation.

## 📄 License

This project is licensed under the Apache 2.0 License. See the [LICENSE](LICENSE) file for details.
