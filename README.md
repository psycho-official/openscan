# OpenScan QR

[![License: MIT](https://img.shields.io/badge/License-MIT-00E5FF.svg)](LICENSE)
[![GitHub release](https://img.shields.io/github/v/release/y2ki7/openscan-qr?include_prereleases&color=00E5FF)](https://github.com/y2ki7/openscan-qr/releases)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84.svg)](https://www.android.com/)
[![Internet Permission](https://img.shields.io/badge/Internet%20Permission-None-success.svg)](#privacy--security)

A fast, intuitive, and **100% offline** QR code and barcode scanner for Android built with **Kotlin**, **Jetpack Compose**, **CameraX**, and **ZXing**.

---

## Features

- **Instant Scanning:** Fast camera detection with tap-to-focus, built-in flashlight toggle, and support for inverted (white-on-black) QR codes.
- **Scan from Gallery:** Import and decode QR codes directly from existing images or screenshots.
- **Smart Actions:** Automatically recognizes URLs (open in browser) and Wi-Fi network QR codes (extracts SSID and copies password in one tap).
- **Clean First-Run Overview:** Transparently displays privacy guarantees on first launch, accessible anytime from the top-left GitHub icon.

---

## Privacy & Security

OpenScan QR is designed from the ground up to respect user privacy:

- **No Internet Access:** `android.permission.INTERNET` and `ACCESS_NETWORK_STATE` are explicitly stripped from the `AndroidManifest.xml`. The app is physically unable to send or receive data.
- **Zero Trackers & Zero Ads:** No Google Play Services, no Firebase, no ML Kit, and no analytics SDKs.
- **Minimal Permissions:** Only requests `CAMERA` access (and `VIBRATE` for haptic feedback).
- **100% Open Source:** Licensed under the MIT License — inspect, audit, or fork the code freely.

---

## Download & Installation

### Option 1: Direct APK (GitHub Releases)
1. Go to the [Latest Release](https://github.com/y2ki7/openscan-qr/releases/latest) page.
2. Download the `.apk` file and install it on your Android device.

### Option 2: Automatic Updates via Obtainium
1. Install [Obtainium](https://github.com/ImranR98/Obtainium).
2. Add this repository URL: `https://github.com/y2ki7/openscan-qr`
3. Receive automatic update notifications whenever a new release is published.

---

## Build from Source

### Prerequisites
- JDK 17
- Android SDK (API 35)

### Command Line
```bash
git clone [https://github.com/y2ki7/openscan-qr.git](https://github.com/y2ki7/openscan-qr.git)
cd openscan-qr
./gradlew assembleRelease
```

The compiled APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## Contributing

Contributions, bug reports, and feature suggestions are welcome! Feel free to open an [Issue](https://github.com/y2ki7/openscan-qr/issues) or submit a Pull Request.

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
