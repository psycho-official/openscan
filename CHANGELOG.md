# Changelog

## 1.0.0

First stable release.

- Scanner: QR plus EAN-13, EAN-8, UPC-A, UPC-E, Code 128 and Code 39 (ZXing, fully local)
- Smart actions: URL, Wi-Fi, vCard (add contact), calendar events, `geo:`, `mailto:`, `tel:`, `smsto:`, `otpauth://` (masked secret, reveal toggle, open 2FA app)
- Privacy: tracking parameter stripping (`utm_*`, `fbclid`, `gclid`, `si`, `ref`, `igshid`), warnings for `http://`, URL shorteners and Punycode domains
- Local history with search, copy, open, share, delete and clear all; Incognito mode; 2FA secrets are never stored
- Offline QR generator (text, URL, clipboard, Wi-Fi) with Save PNG and Share
- Batch scan mode, pinch-to-zoom, torch, import from gallery
- Quick Settings tile and launcher shortcuts (Scan, Gallery, Create)
- Themes: Dark, AMOLED black, Material You
- 11 languages with an in-app picker: English, Français, Español, Deutsch, Italiano, Português, Русский, العربية, 中文, 日本語, हिन्दी
- `INTERNET` and `ACCESS_NETWORK_STATE` are removed from the manifest; zero trackers
