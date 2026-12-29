# iPlay Pro

<div align="center">
  <img src="screenshots/iplay-pro-promo-banner.jpg" alt="iPlay Pro" width="100%" />
  <br />
  <img src="icon.png" alt="iPlay icon" width="120" />
</div>

<div align="center">

**Universal AMOLED media studio for Android &amp; Android TV**

Video · Music · Live IPTV (XMLTV TV Guide) · Radio · Sound Lab · Smart TV Cast

[![GitHub Stars](https://img.shields.io/github/stars/skt019/iPlay?style=for-the-badge&logo=github&color=fbbf24)](https://github.com/skt019/iPlay/stargazers)
[![Latest Release](https://img.shields.io/github/v/release/skt019/iPlay?style=for-the-badge&color=51c8ff)](https://github.com/skt019/iPlay/releases/latest)
[![Total Downloads](https://img.shields.io/github/downloads/skt019/iPlay/total?style=for-the-badge&color=5ee5bd)](https://github.com/skt019/iPlay/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-bb83ff?style=for-the-badge)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&logo=android)
![No Ads &amp; Zero Trackers](https://img.shields.io/badge/Privacy-No%20Ads%20%E2%80%A2%20No%20Trackers-10b981?style=for-the-badge)

[Official Website](https://skt019.github.io/iPlay/) · [Download APK](https://github.com/skt019/iPlay/releases/latest) · [Report a Bug](https://github.com/skt019/iPlay/issues/new/choose) · [Privacy Policy](privacy.html)

> ⭐ **If you find iPlay Pro useful, please give this repository a Star!** It helps more Android users discover an ad-free, open-source alternative.

</div>

## Contents

- [Latest Release — v12.0.0](#latest-release--v1200)
- [Three Editions — iPlay Pro, iPlay TV & iPlay Lite](#android-download)
- [Why Choose iPlay Pro?](#why-choose-iplay-pro)
- [App Highlights](#app-highlights)
- [Screenshot Gallery](#screenshot-gallery)
- [Build from Source](#build-from-source)
- [Contributing &amp; License](#contributing)

---

## Latest Release — v12.0.0

**iPlay v12.0.0** delivers a major calm cinema UI redesign (Netflix / YouTube / MX Player / VLC style), encrypted Private Vault, hardened TLS Watch Party sync, and every v11.7.0 Sound Lab &amp; CoverFlow enhancement:

- **Cinema UI Redesign &amp; Precision Gear Icon:** Matte obsidian surfaces, toned-down theme accents, high-contrast monochrome active pills, sleek floating mini-player, and a redesigned symmetrical 6-tooth outline Settings cogwheel icon.
- **Encrypted Private Vault:** Android Keystore AES-256-GCM chunked encryption at rest with transparent playback/restore decryption, PBKDF2-HMAC-SHA256 PIN hashing, exponential lockout, and canonical path validation.
- **Hardened Watch Party Sync:** TLS MQTT (port 8883 with fallback), safe `JSONObject` serialization, thread-safe socket writes, deterministic broker routing, and retained-message cleanup on close.
- **Sound Lab, CoverFlow &amp; Wired Settings:** Includes v11.7.0 live DSP Test Sound &amp; output route tuning, 3-Deck CoverFlow carousel, smart menu auto-hide pause, smooth audio fade-in, oldest-first disk cache eviction, and next-channel warm-up prefetch.
- **Glass Queue (#36), Blur Art & Dynamic Accent (#37), Icon-Only Controls (#38):** Toggleable UI upgrades in Settings → UI & Themes with clean fallbacks.
- **Android TV D-Pad Focus Fixes (#39):** Clear focus highlight rings and clean remote navigation across Folders/lists, Settings rows, and playback OSD.

## Android Download

<div align="center">

<a href="https://github.com/skt019/iPlay/releases/latest/download/iPlay-v12.0.0.apk"><img src="assets/badges/badge_apk.svg" alt="Direct APK" height="54" /></a>
<a href="https://github.com/skt019/iPlay/releases/latest"><img src="assets/badges/badge_github.svg" alt="GitHub Releases" height="54" /></a>
<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.buddyapps.iplay%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fskt019%2FiPlay%22%2C%22author%22%3A%22skt019%22%2C%22name%22%3A%22iPlay%22%7D"><img src="assets/badges/badge_obtainium.png" alt="Obtainium" height="54" /></a>
<a href="https://orionstore.pages.dev/"><img src="assets/badges/badge_orion.svg" alt="Orion Store" height="54" /></a>

</div>

## Choose Your Edition

Tap an option below to download **iPlay Pro**, **iPlay TV**, or **iPlay Lite**:

<details>
<summary><img src="assets/platforms/android.svg" alt="" width="24" /> <strong> iPlay Pro — Phone &amp; Tablet (v12.0.0)</strong></summary>

Full-freedom universal multi-ABI APK for Android 7.0+ (`minSdkVersion 24`, `targetSdkVersion 36`). Auto-updates strictly to `iPlay Pro`.

[Download iPlay Pro](https://github.com/skt019/iPlay/releases/latest/download/iPlay-v12.0.0.apk) · [All releases](https://github.com/skt019/iPlay/releases) · [APKPure](https://apkpure.net/iplay/com.buddyapps.iplay)
</details>

<details>
<summary><img src="assets/platforms/android-tv.svg" alt="" width="24" /> <strong> iPlay TV — Android TV (v12.0.0)</strong></summary>

Dedicated Leanback & D-pad APK (`armeabi-v7a` + `arm64-v8a` + `x86` + `x86_64`) for Android TV 7.0+. Auto-updates strictly to `iPlay TV`.

[Download iPlay TV](https://github.com/skt019/iPlay/releases/latest/download/iPlay-TV-v12.0.0.apk) · [All releases](https://github.com/skt019/iPlay/releases)
</details>

<details>
<summary><img src="assets/platforms/android.svg" alt="" width="24" /> <strong> iPlay Lite — 100% Offline &amp; Under 10 MB (v1.0.7 · 1.1 MB)</strong></summary>

Ultra-light offline Video &amp; Music player (`com.buddyapps.iplaylite`) with Simple 5-Band EQ &amp; 3D Surround. Auto-updates strictly from [`skt019/iPlay-Lite`](https://github.com/skt019/iPlay-Lite).

[Download iPlay Lite](https://github.com/skt019/iPlay-Lite/releases/latest/download/iPlay-Lite-v1.0.7.apk) · [iPlay Lite Repository](https://github.com/skt019/iPlay-Lite)
</details>


| Platform | Status |
| :--- | :--- |
| iPlay Pro (Phone APK) | Live — v12.0.0 |
| iPlay TV (Android TV APK) | Live — v12.0.0 |
| iPlay Lite (Offline APK) | Live — v1.0.7 ([skt019/iPlay-Lite](https://github.com/skt019/iPlay-Lite)) |
| GitHub Releases | Live — v12.0.0 |
| Official Website | [Live — skt019.github.io/iPlay](https://skt019.github.io/iPlay/) |
| Obtainium | Live |
| Aptoide Connect | Submitted — Pending review |
| Uptodown | Submitted — Pending revision |
| APKPure | [Available on APKPure](https://apkpure.net/iplay/com.buddyapps.iplay) |
| Orion Store | Catalog listed |

## Why Choose iPlay Pro?

| Feature | iPlay Pro | Typical Ad-Supported Players |
| :--- | :--- | :--- |
| **Ads &amp; Trackers** | Zero ads, zero analytics SDKs | Banner/interstitial ads &amp; telemetry |
| **All-in-One Media** | Local Video + Music + IPTV + Radio + Cast | Separate apps required |
| **Rare Formats** | Hardware + LibVLC (`RMVB`, `MKV`, `HEVC`, `AV1`) | Limited codec support |
| **TV Guide &amp; Radio** | Built-in XMLTV EPG + Radio artwork &amp; recording | Usually missing |
| **UI &amp; Privacy** | Pure AMOLED, customizable nav bar, PIN Vault | Locked layouts, no local vault |

## App Highlights

### Custom Bottom Navigation

Move Recent, Folders, Music, Playlists, IPTV, All and Radio anywhere you want from **Settings → UI & Themes → Customize Bottom Navigation**.

IPTV and Radio each have a separate visibility switch, so they can be removed from the bottom bar without removing their features.

### Cinema Video Player

- Universal hardware plus LibVLC playback
- RMVB/RM, MKV, MP4, AVI, FLV, MOV, TS, M2TS, HEVC, AV1 and more
- Side-edge brightness and volume gestures
- Crop Fill, PiP, seek controls and stream statistics
- 2.0x hold speed, pinch zoom and video bookmarks
- AC3, E-AC3, DTS, TrueHD, FLAC, ALAC, OPUS and DSF support

### Hero Music Studio

- Full-bleed album artwork
- Adaptive backdrop and live visualizers
- Lyrics, favourites and queue controls
- Codec and bitrate details
- Waveform seeking and background playback
- DTS:X Pro-inspired virtual speaker stage

### Live IPTV

- Channel categories and favourites
- XMLTV TV Guide for current and next programmes
- Today/Tomorrow and Now filters
- Channel-specific Go Live action
- Custom M3U sources
- In-player channel search, recent channels and reconnect controls

### Live Radio

- Radio Browser station discovery
- India, Hindi, News, Lo-Fi, Jazz and global categories
- Search and saved favourites
- Live station artwork/favicons
- Stream recording to `Music/iPlay Radio`

### Smart TV Cast

- DLNA/UPnP receiver discovery
- Local audio and video casting
- Android System Cast/Miracast alternative

### Privacy

- No trackers
- No ads
- Local media-first experience
- MIT licensed

---

## Screenshot Gallery

<div align="center">

| AMOLED &amp; Themes | UI Theme Gallery | Custom Interface |
| :---: | :---: | :---: |
| <img src="screenshots/01-themes-showcase.png" width="260" alt="AMOLED and themes" /> | <img src="screenshots/02-ui-themes-grid.png" width="260" alt="UI theme gallery" /> | <img src="screenshots/03-customizable-interface.png" width="260" alt="Custom interface" /> |

| Video Formats | Gesture Controls | Subtitles &amp; Sync |
| :---: | :---: | :---: |
| <img src="screenshots/04-video-formats.png" width="260" alt="Video formats" /> | <img src="screenshots/05-gesture-controls.png" width="260" alt="Gesture controls" /> | <img src="screenshots/06-subtitles-sync.png" width="260" alt="Subtitles and sync" /> |

| Private Vault | Ad-Free Open Source | Live IPTV |
| :---: | :---: | :---: |
| <img src="screenshots/07-private-vault.png" width="260" alt="Private vault" /> | <img src="screenshots/08-adfree-open-source.png" width="260" alt="Ad-free open source" /> | <img src="screenshots/09-iptv-live-hub.png" width="260" alt="Live IPTV" /> |

| Music &amp; Atmos Studio |
| :---: |
| <img src="screenshots/10-music-dolby-studio.png" width="260" alt="Music and Atmos studio" /> |

</div>

---

## Project Details

- Package: `com.buddyapps.iplay`
- Minimum Android: 8.0 (API 26)
- Target Android: API 34/36 build support
- Architecture: ARM64 + native LibVLC components
- Developer: [**Santosh** ❤️ **Thakur**](https://github.com/skt019)
- Support: `skt019@gmail.com`

## Build from Source

```bash
git clone https://github.com/skt019/iPlay.git
cd iPlay
bash build.sh
```

The signed APK is generated at `build/app.apk`.

## Contributing

Contributions, bug reports, and feature ideas are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) or open an issue using the [issue templates](https://github.com/skt019/iPlay/issues/new/choose).

If this project saved you time or replaced ad-heavy media apps, consider starring the repo or sharing [https://skt019.github.io/iPlay/](https://skt019.github.io/iPlay/).

## License

Released under the [MIT License](LICENSE). See [SECURITY.md](SECURITY.md) for reporting vulnerabilities.
