# iPlay Pro

<p align="center">
  <img src="screenshots/iplay-pro-promo-banner.jpg" alt="iPlay Pro — No Track, No Ads, Open Source" width="100%" />
</p>

<p align="center">
  <img src="icon.png" alt="iPlay Logo" width="136" />
</p>

<p align="center">
  <strong>No Track • No Ads • Pure Black AMOLED Video, Music &amp; Live IPTV Player</strong><br/>
  Universal LibVLC + HW Playback • 1,600+ Indian Live IPTV Channels • 3D Wave Music Studio • Sound Lab (7 Spatial Audio Engines) • Clean PiP • 🔒 4-Digit PIN Vault
</p>

<p align="center">
  <a href="https://skt019.github.io/iPlay/"><strong>🌐 Official Website</strong></a> •
  <a href="https://github.com/skt019/iPlay/releases/latest"><strong>⬇ Download v9.17.3 APK</strong></a> •
  <a href="https://github.com/skt019/iPlay/releases"><strong>All Releases</strong></a>
</p>

---

**iPlay** (`com.buddyapps.iplay`) is a fast, lightweight, privacy-first (**Zero Tracking • Zero Ads**) open-source Android media studio built for effortless OLED efficiency and smooth performance. Whether you are watching 4K MKV/HEVC movies, listening to lossless FLAC/ALAC tracks with Dolby Atmos 7.1, or streaming 1,600+ live Indian IPTV channels, iPlay keeps everything responsive, clutter-free, and private.

- **Package ID:** `com.buddyapps.iplay`
- **Privacy Guarantee:** **No Track • No Ads • Offline-First • Open Source (MIT)**
- **Compatibility:** Android 8.0+ (Min SDK 26 • Target SDK 34 • ARM64 Universal Codec Engine)
- **Developer:** ![Santosh ❤️ Thakur](assets/branding/santosh_thakur_dark.gif) (`skt019@gmail.com`)

---

## Download &amp; Open-Source App Stores

<p align="center">
  <a href="https://github.com/skt019/iPlay/releases/latest/download/iPlay-v9.17.3.apk"><img src="assets/badges/badge_apk.svg" alt="Download Direct APK v9.17.3" height="54" /></a>
  <a href="https://github.com/skt019/iPlay/releases/latest"><img src="assets/badges/badge_github.svg" alt="Get it on GitHub Releases" height="54" /></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.buddyapps.iplay%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fskt019%2FiPlay%22%2C%22author%22%3A%22skt019%22%2C%22name%22%3A%22iPlay%22%7D"><img src="assets/badges/badge_obtainium.png" alt="Get it on Obtainium" height="54" /></a>
  <a href="https://orionstore.pages.dev/"><img src="assets/badges/badge_orion.svg" alt="Get it on Orion Store" height="54" /></a>
  <a href="https://www.openapk.net/search/?q=com.buddyapps.iplay"><img src="assets/badges/badge_openapk.svg" alt="OpenAPK Directory" height="54" /></a>
  <a href="STORE_SUBMISSION.md#3-f-droid-official"><img src="assets/badges/badge_fdroid.svg" alt="Preparing for F-Droid" height="54" /></a>
</p>

- **Official Website:** [https://skt019.github.io/iPlay/](https://skt019.github.io/iPlay/)
- **Direct Latest APK:** [iPlay-v9.17.3.apk](https://github.com/skt019/iPlay/releases/latest/download/iPlay-v9.17.3.apk)
- **Releases Archive:** [GitHub Releases](https://github.com/skt019/iPlay/releases)
- **Obtainium Config:** [`obtainium.json`](obtainium.json) · Source URL: `https://github.com/skt019/iPlay`
- **License:** [MIT License](LICENSE)

### Store Distribution Status

| Store / Platform | Status | Download / Listing Link |
| :--- | :--- | :--- |
| **Direct Signed APK** | ✅ Live (`v9.17.3`) | [iPlay-v9.17.3.apk](https://github.com/skt019/iPlay/releases/latest/download/iPlay-v9.17.3.apk) |
| **GitHub Releases** | ✅ Live (`v9.17.3`) | [GitHub Releases](https://github.com/skt019/iPlay/releases/latest) |
| **Official Website** | ✅ Live | [skt019.github.io/iPlay](https://skt019.github.io/iPlay/) |
| **Obtainium** | ✅ Auto-Update Live | [`obtainium.json`](obtainium.json) |
| **Orion Store** | ✅ Catalog Listed (`id: iplay`) | [orionstore.pages.dev](https://orionstore.pages.dev/) |
| **OpenAPK** | 🟡 Review Pending | [Submit / Search OpenAPK](https://www.openapk.net/search/?q=com.buddyapps.iplay) · [`STORE_SUBMISSION.md`](STORE_SUBMISSION.md) |
| **F-Droid (Official)** | 🟡 Gradle Migration Planned | [`STORE_SUBMISSION.md`](STORE_SUBMISSION.md#3-f-droid-official) |

> **Install note:** iPlay is distributed directly without Google Play, so Android shows a standard one-time unknown-source prompt. Tap **Install** / **Install anyway**, or track updates cleanly via **Obtainium** / **Orion Store**.

---

## What’s New in v9.17.3

- **Transparent Developer Signature:** Updated the supplied animated name graphic with a transparent background and removed its center Gemini mark, keeping the original lettering and adding a small red heart.
- **VLC Stability:** Fixed a native LibVLC abort in OGG demuxing and delayed video-surface release until VLC confirms that its output has detached.
- **Music Seeking & Timeline Polish:** Queues seek requests while a track is preparing, preserves the current position when a touch gesture is cancelled, and adds a subtle animated playhead glow.

- **Cleaner Sound Lab Settings (`v9.15.1`):** Removed the extra "Browse & Compare All 7 Engines" row in `SOUND LAB` so it opens straight into all **7 spatial engines**.
- **Effective & Distinct Sound Lab DSP (`v9.15.0`):** Every one of the 7 engines (*Dolby Atmos Studio, DTS:X, Eclipsa Audio, Auro-3D, DTS Virtual, Sony 360 Reality Audio, Apple Spatial Audio*) runs its own unmistakable **10-band acoustic signature curve** (`-6dB` to `+12dB`, synced identically with the drawn studio curve graph) plus live **LibVLC `headphone` binaural & `stereo_widen` hall spatializers** across Music & Video.
- **8-Category Serial Settings Hub:** Settings is now cleanly structured into **8 serial master hubs** (`SOUND LAB` → `UI & THEMES` → `VIDEO PLAYBACK` → `GESTURES & CONTROLS` → `LIBRARY` → `STORAGE & BATTERY` → `LIVE IPTV (INDIA & CUSTOM M3U)` → `APP UPDATES (GITHUB)`), each containing all related options plus **Video Enhance HD Preset**, **Smart Resume Rewind**, **Hold 2.0x & Pinch-to-Zoom toggles**, **Default Launch Tab**, **1-Tap Cache Cleaner**, and **In-App What’s New**.
- **Single Top-Right Settings Icon:** Replaced the dual top-right gear + 3-dot icon pair with a single clean custom vector cogwheel Settings button.
- **7 Dedicated Sound Lab Engine Studios (`v9.14.0`–`v9.15.0`):** Tapping any engine opens its own unique studio with a prominent **Activate** control at the top, custom curve graphic, 3 capabilities, and 5 tuning modes.

---

## Core Capabilities

- **🎬 Pro Video Player (`PlayerActivity` + `UniversalPlayer`):**
  - Dual Hardware `MediaPlayer` + bundled **LibVLC FFmpeg** engine supporting `.mp4`, `.mkv`, `.avi`, `.flv`, `.wmv`, `.mov`, `.webm`, `.ts`, `.m2ts`, `.vob`, `.mpg`, `.rmvb`, `.divx`, `.xvid`, `.3gp`, `.ogv`, `.hevc`, `.av1`, plus AC3 / E-AC3 / DTS / TrueHD / FLAC / ALAC / OPUS / DSF audio.
  - Long-press **2.0x Hold-to-Speed**, **Pinch-to-Zoom (1x–3x) & Mirror Flip**, **Clean Floating PiP**, **Live Seekbar Frame Preview**, **📸 HD Snapshots**, **🔖 Video Bookmarks**, **🔁 A-B Loop**, **Video Enhance HD Studio**, and gesture Brightness/Volume OSD.
- **📡 Live Indian IPTV Hub (`PrismCatalogSync` + `IptvStore` + `IptvLogoLoader`):**
  - Dedicated **Live** & **★ Favourite** IPTV tabs with **1,600+ channels** categorized cleanly, official cached PNG logos (with monogram fallback), YouTube-style **1080p / 720p / 480p / 360p Quality Picker**, **Swipe-Up Similar Channels Drawer**, **5–9s Smart Offline Recovery Popup**, and editable custom M3U URLs in Settings.
- **🎵 3D Wave Music Studio & Background Service (`MusicPlaybackService`):**
  - **9 Music Visualizers** including the DTS:X Pro-inspired virtual speaker stage, Up & Down Waveform Seekbar with animated playhead glow, **25 Bundled Studio Covers**, **Mood Studio** (*Slowed + Reverb*, *Nightcore*, *Deep Vocal*), `.lrc` Lyrics viewer, Sleep Timer (*Stop After Track*), and persistent lock-screen `MediaSession` notification controls.
- **🎧 Dolby Atmos 7.1 Surround Room (`DolbyAudioEngine` + `DolbyDialogHelper`):**
  - Interactive 7.1 speaker stage (`FL`, `FR`, `C`, `LFE`, `SL`, `SR`, `RL`, `RR`), Virtual Effect Modes (`Auto 3D`, `Binaural 7.1`, `Transaural Stage`), 6 sound profiles, Bluetooth disconnect auto-pause, and LibVLC 10-band software EQ.
- **🔒 Private 4-Digit PIN Vault (`PrivateVaultStore`):**
  - Move private clips out of public tabs and Gallery/file managers into an encrypted/isolated PIN-locked vault, and restore them anytime.

---

## Feature Showcase

| Choose Your Theme | UI &amp; Themes Wireframe Cards | Customizable Interface | Video Formats (4K HDR / MKV) |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/01-themes-showcase.png" width="210" alt="iPlay Themes Showcase" /> | <img src="screenshots/02-ui-themes-grid.png" width="210" alt="iPlay UI and Themes Grid" /> | <img src="screenshots/03-customizable-interface.png" width="210" alt="iPlay Customizable Interface" /> | <img src="screenshots/04-video-formats.png" width="210" alt="iPlay Video Formats" /> |

| Effortless Gestures | Subtitles &amp; Live Sync | Private 4-Digit PIN Vault | Free &amp; Open Source |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/05-gesture-controls.png" width="210" alt="iPlay Gesture Controls" /> | <img src="screenshots/06-subtitles-sync.png" width="210" alt="iPlay Subtitles Sync" /> | <img src="screenshots/07-private-vault.png" width="210" alt="iPlay Private PIN Vault" /> | <img src="screenshots/08-adfree-open-source.png" width="210" alt="iPlay Ad-Free Open Source" /> |

| 1,708+ Live Indian IPTV Hub | 9-Mode Music Visualizer &amp; Atmos 7.1.2 | | |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/09-iptv-live-hub.png" width="210" alt="iPlay Live IPTV Hub" /> | <img src="screenshots/10-music-dolby-studio.png" width="210" alt="iPlay Music Visualizer & Dolby Atmos" /> | | |

---

## Building from Source

```bash
git clone https://github.com/skt019/iPlay.git
cd iPlay
bash build.sh
```

The signed APK is generated at `build/app.apk`.

## License

Released under the [MIT License](LICENSE).
