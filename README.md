# iPlay Pro

<p align="center">
  <img src="icon.png" alt="iPlay Logo" width="136" />
</p>

<p align="center">
  <strong>No Track • No Ads • Pure Black AMOLED Video, Music &amp; Live IPTV Player</strong><br/>
  Universal LibVLC + HW Playback • 1,600+ Indian Live IPTV Channels • 3D Wave Music Studio • Dolby Atmos 7.1 • Clean PiP • 🔒 4-Digit PIN Vault
</p>

<p align="center">
  <a href="https://skt019.github.io/iPlay/"><strong>🌐 Official Website</strong></a> •
  <a href="https://github.com/skt019/iPlay/releases/latest"><strong>⬇ Download v9.9.9 APK</strong></a> •
  <a href="https://github.com/skt019/iPlay/releases"><strong>All Releases</strong></a>
</p>

---

**iPlay** (`com.buddyapps.iplay`) is a fast, lightweight, privacy-first (**Zero Tracking • Zero Ads**) open-source Android media studio built for effortless OLED efficiency and smooth performance. Whether you are watching 4K MKV/HEVC movies, listening to lossless FLAC/ALAC tracks with Dolby Atmos 7.1, or streaming 1,600+ live Indian IPTV channels, iPlay keeps everything responsive, clutter-free, and private.

- **Package ID:** `com.buddyapps.iplay`
- **Privacy Guarantee:** **No Track • No Ads • Offline-First • Open Source (MIT)**
- **Compatibility:** Android 8.0+ (Min SDK 26 • Target SDK 34 • ARM64 Universal Codec Engine)
- **Developer:** Santosh Thakur (`skt019@gmail.com`)

---

## Download & Automatic Updates

- **Official Website:** [https://skt019.github.io/iPlay/](https://skt019.github.io/iPlay/)
- **Direct Latest APK:** [iPlay-v9.9.9.apk](https://github.com/skt019/iPlay/releases/latest/download/iPlay-v9.9.9.apk)
- **Releases Archive:** [GitHub Releases](https://github.com/skt019/iPlay/releases)
- **Obtainium Config:** [`obtainium.json`](obtainium.json) · Source URL: `https://github.com/skt019/iPlay`
- **License:** [MIT License](LICENSE)

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.buddyapps.iplay%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fskt019%2FiPlay%22%2C%22author%22%3A%22skt019%22%2C%22name%22%3A%22iPlay%22%7D">
  <img src="assets/badges/badge_obtainium.png" alt="Get it on Obtainium" height="52" />
</a>

### Store Distribution Status

| Channel | Status |
| :--- | :--- |
| **GitHub Releases** | ✅ Live (`v9.9.9` APK + Fastlane metadata) |
| **Official Website** | ✅ Live at [skt019.github.io/iPlay](https://skt019.github.io/iPlay/) |
| **Obtainium** | ✅ Live via [`obtainium.json`](obtainium.json) |
| **Orion Store** | ✅ Listed (`id: iplay`); package/v9.9.5 update queued in [Orion-Data#4156](https://github.com/RookieEnough/Orion-Data/issues/4156) |
| **OpenAPK** | 🟡 Submitted — see [`STORE_SUBMISSION.md`](STORE_SUBMISSION.md) |
| **F-Droid (official)** | 🟡 Requires Gradle migration from `build.sh` — see [`STORE_SUBMISSION.md`](STORE_SUBMISSION.md) |

> **Install note:** iPlay is distributed directly without Google Play, so Android shows a standard one-time unknown-source prompt. Tap **Install** / **Install anyway**, or track updates cleanly via **Obtainium**.

---

## What’s New in v9.9.9

- **Swipe Left / Right to Change Songs:** Swipe smoothly across the Music Player screen to skip Next or Previous tracks (toggleable anytime in Player Menu & Settings).
- **8-Mode Music Visualizer Studio + 6 Color Palettes:** Classic 4 modes expanded to 8 (*Aurora Mirror Bars, Atmos Galaxy Burst, Cyber Laser Crown, Waveform Tunnel*, plus upgraded *7.1 Orbit* & *Vinyl Turntable* with tonearm stylus) + Color Palette & Beat Reactivity slider.
- **Dolby Atmos 7.1.2 & Mood/Pitch Studio:** Added *Concert Hall* & *Gaming 3D* sound profiles, *3D Height Channels* & *Acoustic Soundstage Width* sliders, overhead *TF/TR* dome arcs, 1-tap *Sweep 8 Ch* room calibration, and live custom Speed (`0.50x–2.00x`) & Pitch (`0.60x–1.50x`) sliders.
- **1,708 Verified Live IPTV + Pinch-to-Zoom Grids (v9.9.7–v9.9.9):** Removed 198 broken streams and added 250+ verified Indian/Hindi/Bhojpuri feeds inside 3-column IPTV grids and 2-column Video/Music grids with 2-finger pinch-to-zoom.

---

## Core Capabilities

- **🎬 Pro Video Player (`PlayerActivity` + `UniversalPlayer`):**
  - Dual Hardware `MediaPlayer` + bundled **LibVLC FFmpeg** engine supporting `.mp4`, `.mkv`, `.avi`, `.flv`, `.wmv`, `.mov`, `.webm`, `.ts`, `.m2ts`, `.vob`, `.mpg`, `.rmvb`, `.divx`, `.xvid`, `.3gp`, `.ogv`, `.hevc`, `.av1`, plus AC3 / E-AC3 / DTS / TrueHD / FLAC / ALAC / OPUS / DSF audio.
  - Long-press **2.0x Hold-to-Speed**, **Pinch-to-Zoom (1x–3x) & Mirror Flip**, **Clean Floating PiP**, **Live Seekbar Frame Preview**, **📸 HD Snapshots**, **🔖 Video Bookmarks**, **🔁 A-B Loop**, **Video Enhance HD Studio**, and gesture Brightness/Volume OSD.
- **📡 Live Indian IPTV Hub (`PrismCatalogSync` + `IptvStore` + `IptvLogoLoader`):**
  - Dedicated **Live** & **★ Favourite** IPTV tabs with **1,600+ channels** categorized cleanly, official cached PNG logos (with monogram fallback), YouTube-style **1080p / 720p / 480p / 360p Quality Picker**, **Swipe-Up Similar Channels Drawer**, **5–9s Smart Offline Recovery Popup**, and editable custom M3U URLs in Settings.
- **🎵 3D Wave Music Studio & Background Service (`MusicPlaybackService`):**
  - **4 Music Visualizers** (*7.1 Orbit Stage*, *Neon Spectrum Halo*, *Pulse Rings*, *Vinyl Turntable*), Up & Down Waveform Seekbar, **25 Bundled Studio Covers**, **Mood Studio** (*Slowed + Reverb*, *Nightcore*, *Deep Vocal*), `.lrc` Lyrics viewer, Sleep Timer (*Stop After Track*), and persistent lock-screen `MediaSession` notification controls.
- **🎧 Dolby Atmos 7.1 Surround Room (`DolbyAudioEngine` + `DolbyDialogHelper`):**
  - Interactive 7.1 speaker stage (`FL`, `FR`, `C`, `LFE`, `SL`, `SR`, `RL`, `RR`), Virtual Effect Modes (`Auto 3D`, `Binaural 7.1`, `Transaural Stage`), 6 sound profiles, Bluetooth disconnect auto-pause, and LibVLC 10-band software EQ.
- **🔒 Private 4-Digit PIN Vault (`PrivateVaultStore`):**
  - Move private clips out of public tabs and Gallery/file managers into an encrypted/isolated PIN-locked vault, and restore them anytime.

---

## Feature Showcase

| Library • Liquid Glass & Playlists | Live Indian IPTV & ★ Favourites | Video Player • Quality & Clean PiP | Music Studio • 3D Orbit & Wave |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/01-library-playlists.png" width="210" alt="iPlay Library Playlists" /> | <img src="screenshots/02-iptv-indian-channels.png" width="210" alt="Live Indian IPTV Hub" /> | <img src="screenshots/03-video-player-quality.png" width="260" alt="Fullscreen Video Player" /> | <img src="screenshots/04-music-player-3d.png" width="210" alt="Music Player 3D Soundstage" /> |

| Dolby Atmos 7.1 Surround Stage | 🔒 Private 4-Digit PIN Vault | Settings • IPTV & Auto-Update | |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/06-dolby-7-1-surround.png" width="210" alt="Dolby Atmos 7.1 Surround" /> | <img src="screenshots/07-private-vault-pin.png" width="210" alt="Private PIN Vault" /> | <img src="screenshots/08-settings-iptv-update.png" width="210" alt="Settings & GitHub Auto-Update" /> | |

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
