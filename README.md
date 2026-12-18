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

- [Latest Release — v10.10.0](#latest-release--v10100)
- [iPlay Editions — Pro & Lite](#android-download)
- [Why Choose iPlay Pro?](#why-choose-iplay-pro)
- [App Highlights](#app-highlights)
- [Screenshot Gallery](#screenshot-gallery)
- [Build from Source](#build-from-source)
- [Contributing &amp; License](#contributing)

---

## Latest Release — v10.10.0

**iPlay v10.10.0** gives iPlay Pro full-freedom performance alongside dedicated website hosting for **iPlay Lite** (`skt019/iPlay-Lite`):

- **Full-Freedom Smoothness (`v10.10.0`):** `android:largeHeap="true"`, up to 96 MB HD thumbnail LRU cache, 24 MB folder collage cache, 20 MB inline preview cache, 400 cached IPTV channel logos, higher concurrency across async loaders, and visible-card-only metadata refresh to eliminate list relayout stutter.
- **Strict Edition Isolation:** `com.buddyapps.iplay` updates strictly from [`skt019/iPlay`](https://github.com/skt019/iPlay) and skips Lite assets, while **iPlay Lite** (`com.buddyapps.iplaylite`) updates independently from [`skt019/iPlay-Lite`](https://github.com/skt019/iPlay-Lite).
- **Previous Highlights (`v10.09.9`):** real LibVLC 7.1 HRTF &amp; Sound Lab DSP engines, multi-ABI Smart TV compatibility, HLS radio recording, mini-player artwork, and issues #24–#34 resolved.

## Android Download

<div align="center">

<a href="https://github.com/skt019/iPlay/releases/latest/download/iPlay-v10.10.0.apk"><img src="assets/badges/badge_apk.svg" alt="Direct APK" height="54" /></a>
<a href="https://github.com/skt019/iPlay/releases/latest"><img src="assets/badges/badge_github.svg" alt="GitHub Releases" height="54" /></a>
<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.buddyapps.iplay%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fskt019%2FiPlay%22%2C%22author%22%3A%22skt019%22%2C%22name%22%3A%22iPlay%22%7D"><img src="assets/badges/badge_obtainium.png" alt="Obtainium" height="54" /></a>
<a href="https://orionstore.pages.dev/"><img src="assets/badges/badge_orion.svg" alt="Orion Store" height="54" /></a>

</div>

## Choose Your Edition &amp; Platform

Tap a platform card below to download **iPlay Pro** or the ultra-lightweight **iPlay Lite** companion app.

<details>
<summary><img src="assets/platforms/android.svg" alt="" width="24" /> <strong> iPlay Pro — Android phone &amp; tablet (v10.10.0)</strong></summary>

Full-freedom universal multi-ABI APK for Android 7.0+ (`minSdkVersion 24`, `targetSdkVersion 36`), updates from `skt019/iPlay`.

[Download Pro APK](https://github.com/skt019/iPlay/releases/latest/download/iPlay-v10.10.0.apk) · [All iPlay Pro releases](https://github.com/skt019/iPlay/releases)
</details>

<details>
<summary><img src="assets/platforms/android-tv.svg" alt="" width="24" /> <strong> iPlay Pro — Android TV (v10.10.0)</strong></summary>

Universal `armeabi-v7a` + `arm64-v8a` + `x86` + `x86_64` APK with Leanback TV banner, D-pad controls, and Android 7.0+ support.

[Download Android TV APK](https://github.com/skt019/iPlay/releases/latest/download/iPlay-TV-v10.10.0.apk) · [All releases](https://github.com/skt019/iPlay/releases)
</details>

<details>
<summary><img src="assets/platforms/android.svg" alt="" width="24" /> <strong> iPlay Lite — 100% Offline &amp; Under 10 MB (v1.0.1 · 1.1 MB)</strong></summary>

Ultra-light offline Video &amp; Music player (`com.buddyapps.iplaylite`) with Simple 5-Band EQ &amp; 3D Surround, hosted on its own repository [`skt019/iPlay-Lite`](https://github.com/skt019/iPlay-Lite).

[Download iPlay Lite APK](https://github.com/skt019/iPlay-Lite/releases/latest/download/iPlay-Lite-v1.0.1.apk) · [iPlay Lite Repository](https://github.com/skt019/iPlay-Lite)
</details>


| Platform | Status |
| :--- | :--- |
| Direct APK (iPlay Pro) | Live — v10.10.0 |
| Direct APK (iPlay Lite) | Live — v1.0.1 ([skt019/iPlay-Lite](https://github.com/skt019/iPlay-Lite)) |
| GitHub Releases | Live — v10.10.0 |
| Official Website | [Live — skt019.github.io/iPlay](https://skt019.github.io/iPlay/) |
| Obtainium | Live |
| Aptoide Connect | Submitted — Pending review |
| Uptodown | Submitted — Pending revision |
| APKPure | Submitted — Review pending |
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
- Developer: Santosh Thakur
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
