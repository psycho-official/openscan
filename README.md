```markdown
<h1 align="center">OpenScan</h1>

<p align="center">
  Private, offline QR &amp; barcode scanner for Android.
</p>

<p align="center">
  <a href="https://github.com/psycho-official/openscan/releases"><img src="https://img.shields.io/github/v/release/psycho-official/openscan?include_prereleases&color=blue&label=release" alt="Release"></a>
  <a href="https://github.com/psycho-official/openscan/actions/workflows/release.yml"><img src="https://github.com/psycho-official/openscan/actions/workflows/release.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green" alt="MIT License"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/network%20permission-none-brightgreen" alt="Network permission: none">
  <a href="https://github.com/psycho-official/openscan/stargazers"><img src="https://img.shields.io/github/stars/psycho-official/openscan?style=flat&color=yellow" alt="GitHub stars"></a>
</p>

<p align="center">
  <img src="assets/screen-1.png" alt="Scanner" width="260">
  <img src="assets/screen-2.png" alt="Result sheet" width="260">
</p>

## Features

- **QR codes & barcodes**: scans all common 1D/2D formats via ZXing.
- **Smart actions**: open links, add contacts, join Wi-Fi, compose emails/SMS, add calendar events, view locations.
- **Masked 2FA**: one-time-password secrets are hidden by default and revealed on demand.
- **Local URL tracker stripper**: removes tracking parameters (`utm_*`, `fbclid`, `gclid`, …) on-device before opening links.
- **Local history + incognito mode**: scan history stays on your device; incognito disables saving entirely.
- **Offline QR generator**: create QR codes for text, links, Wi-Fi and more without any network.
- **Batch scan**: scan multiple codes in a row and review them together.
- **Quick Settings tiles & shortcuts**: launch the scanner in one tap.
- **Themes**: light, dark, and system-adaptive.
- **11 languages**.

## Privacy

OpenScan declares **no `INTERNET` permission**. It cannot send data anywhere.

- Everything (scanning, tracker stripping, history, QR generation) runs on-device.
- No analytics, no ads, no telemetry, no accounts.
- History is stored locally and can be cleared at any time.

## Installation

1. Download the latest APK from the [Releases](https://github.com/psycho-official/openscan/releases) page.
2. Allow installation from unknown sources if prompted.
3. Open the APK and install.

Requires Android 7.0 (API 24) or higher.

## Build

Requirements: JDK 17+, Android SDK.

```bash
git clone https://github.com/psycho-official/openscan.git
cd openscan
./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/`.

**Stack:** Kotlin · Jetpack Compose · ZXing

## License

Released under the [MIT License](LICENSE).
```
