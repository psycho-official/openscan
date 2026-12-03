<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="OpenScan icon">
</p>

<h1 align="center">OpenScan</h1>

<p align="center">
  A private, offline QR code and barcode scanner for Android.<br>
  No network permission. No trackers. No ads. Open source.
</p>

<p align="center">
  <a href="https://github.com/psycho-official/openscan/releases"><img src="https://img.shields.io/github/v/release/psycho-official/openscan?include_prereleases" alt="Latest release"></a>
  <a href="https://github.com/psycho-official/openscan/actions/workflows/ci.yml"><img src="https://github.com/psycho-official/openscan/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/psycho-official/openscan" alt="MIT license"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/network%20permission-none-00E5FF" alt="No network permission">
  <a href="https://github.com/psycho-official/openscan/stargazers"><img src="https://img.shields.io/github/stars/psycho-official/openscan?style=flat" alt="Stars"></a>
</p>

## Screenshots

<p align="center">
  <img src="assets/screen1.png" width="260" alt="Scanner">
  <img src="assets/screen2.png" width="260" alt="Result sheet">
</p>

## Features

- **Scan** QR codes plus EAN-13, EAN-8, UPC-A, UPC-E, Code 128 and Code 39, from the camera or from a gallery image
- **Smart actions** for links, Wi-Fi, contacts (vCard), calendar events, `geo:`, `mailto:`, `tel:`, `smsto:` and `otpauth://`
- **2FA codes**: the secret is masked by default, with a reveal toggle and a shortcut to your 2FA app. Secrets are never saved to history
- **Link safety**, computed locally: tracking parameters are stripped (`utm_*`, `fbclid`, `gclid`, `si`, `ref`, `igshid`) with a choice between *Open clean link* and *Open original*, plus warnings for `http://`, URL shorteners and Punycode look-alike domains
- **History** stored only on the device: search, copy, open, share, delete, clear all. **Incognito** mode pauses it instantly
- **Create** QR codes offline from text, a URL, the clipboard or Wi-Fi credentials, then save as PNG or share
- **Batch scan** (vibrates and saves without opening the result sheet), **pinch-to-zoom**, torch
- **Android integration**: Quick Settings tile and launcher shortcuts (Scan, Gallery, Create)
- **Themes**: Dark, AMOLED black, Material You
- **11 languages** with an in-app picker: English, Français, Español, Deutsch, Italiano, Português, Русский, العربية, 中文, 日本語, हिन्दी

## Privacy

OpenScan is built so that privacy is verifiable rather than promised.

| Permission | Used for |
| --- | --- |
| `CAMERA` | Scanning |
| `VIBRATE` | Haptic feedback in batch mode |

The manifest explicitly removes network access, even if a dependency tried to add it:

```xml
<uses-permission android:name="android.permission.INTERNET" tools:node="remove" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" tools:node="remove" />
```

You can check any APK yourself:

```bash
# Android SDK build-tools
aapt2 dump permissions OpenScan-v1.0.0.apk
# expected: only android.permission.CAMERA and android.permission.VIBRATE
```

The CI and release workflows also fail the build if the merged manifest contains a network permission.

- No analytics, crash reporting, ads or Google services. Dependencies: AndroidX (AppCompat, CameraX) and [ZXing](https://github.com/zxing/zxing) core.
- History lives in a private JSON file in the app storage, excluded from backups (`allowBackup="false"`).
- Opening a link, contact or calendar entry hands it to another app on your device; OpenScan itself never goes online.

## Install

Download the latest APK from the [Releases](https://github.com/psycho-official/openscan/releases) page and verify it against `SHA256SUMS.txt`:

```bash
sha256sum -c SHA256SUMS.txt
```

Requires Android 7.0 (API 24) or newer.

## Build

```bash
git clone https://github.com/psycho-official/openscan.git
cd openscan
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew assembleRelease      # app/build/outputs/apk/release/
```

Requires JDK 17 and the Android SDK (API 34). Or open the folder in Android Studio.

### Releasing

Push a tag like `v1.0.0`; the `Release` workflow builds the APK, writes `SHA256SUMS.txt` and publishes a GitHub release.

For a properly signed release, add these repository secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the release APK is signed with the debug key.

## Project layout

```
app/src/main/java/org/openscan/qr/
  MainActivity.kt      scanner, result sheet, batch mode, zoom
  HistoryActivity.kt   search and manage scans
  CreateActivity.kt    offline QR generator
  SettingsActivity.kt  language and theme
  QrParser.kt          content detection (URL, Wi-Fi, vCard, events, OTP, barcodes)
  UrlTools.kt          tracking stripper and link warnings
  HistoryStore.kt      local JSON history
  ScanTileService.kt   Quick Settings tile
```

Translations live in `app/src/main/res/values-*/strings.xml`. Adding a language means adding a folder and an entry in `Lang.kt` and `res/xml/locales_config.xml`.

## Contributing

Issues and pull requests are welcome. Please keep the project's guarantees: no network permission, no trackers, no proprietary SDKs.

## License

[MIT](LICENSE)
