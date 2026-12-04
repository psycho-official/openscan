<div align="center">

# OpenScan

**A private, offline QR code and barcode scanner for Android.**  
No network permission. No trackers. No ads. Open source.

[![Release](https://img.shields.io/github/v/release/psycho-official/openscan?color=blue&label=release)](https://github.com/psycho-official/openscan/releases)
[![CI](https://github.com/psycho-official/openscan/actions/workflows/release.yml/badge.svg)](https://github.com/psycho-official/openscan/actions/workflows/release.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Network Permission](https://img.shields.io/badge/network%20permission-none-00B4D8)
[![Stars](https://img.shields.io/github/stars/psycho-official/openscan?style=flat)](https://github.com/psycho-official/openscan/stargazers)

</div>

---

## Screenshots

<p align="center">
  <img src="asset/screen%201.png" alt="Scanner" width="260" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="asset/screen%202.png" alt="Result sheet" width="260" />
</p>

---

## Features

- **Scan:** QR codes plus EAN-13, EAN-8, UPC-A, UPC-E, Code 128, and Code 39, directly from the camera or from a gallery image.
- **Smart actions:** Instant actions for links, Wi-Fi networks, contacts (vCard), calendar events, `geo:`, `mailto:`, `tel:`, `smsto:`, and `otpauth://`.
- **2FA codes:** Secrets are masked by default with a reveal toggle and a quick shortcut to your 2FA app. Secrets are never saved to history.
- **Link safety (computed locally):** Tracking parameters (`utm_*`, `fbclid`, `gclid`, `si`, `ref`, `igshid`) are stripped automatically with a choice between *Open clean link* and *Open original*, plus warnings for unencrypted `http://`, URL shorteners, and Punycode look-alike domains.
- **Local history:** Stored exclusively on your device with search, copy, open, share, delete, and clear all. **Incognito mode** pauses history saving instantly.
- **Create QR codes:** Generate QR codes offline from text, a URL, the clipboard, or Wi-Fi credentials, then save as PNG or share.
- **Batch scan:** Continuous scanning that vibrates and saves without opening the result sheet, complete with **pinch-to-zoom** and torch control.
- **Android integration:** Quick Settings tile and launcher shortcuts (*Scan*, *Gallery*, *Create*).
- **Themes:** Dark, AMOLED black, and Material You dynamic colors.
- **11 languages:** Built-in in-app picker supporting English, Français, Español, Deutsch, Italiano, Português, Русский, العربية, 中文, 日本語, and हिन्दी.

---

## Privacy & Permissions

- **Zero network access:** `INTERNET` is completely absent from the app manifest. Data can physically never leave your device.
- **Minimal permissions:** Only `CAMERA` is requested (and remains optional if you only scan images from your gallery).
- **100% on-device processing:** Barcode decoding, tracking parameter removal, and QR generation run entirely locally.

---

## Installation

1. Go to the [**Releases**](https://github.com/psycho-official/openscan/releases) page and download the latest `.apk` file.
2. Open the downloaded file on your Android device (Android 7.0 or higher) and allow installation from unknown sources if prompted.
3. Install and launch **OpenScan**.

---

## Tech Stack & Building

Built with **Kotlin**, **Jetpack Compose**, and **ZXing**.

```bash
git clone [https://github.com/psycho-official/openscan.git](https://github.com/psycho-official/openscan.git)
cd openscan
./gradlew assembleDebug
