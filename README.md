<div align="center">

<br/>
<br/>

<img src="Logo.png" alt="SoundChord app icon" width="200" />

# SoundChord

### Aesthetic & Modular YouTube Music Client

<br/>

[![Latest release](https://img.shields.io/github/v/release/808andrex/SoundChord?style=for-the-badge&labelColor=0d1117)](https://github.com/808andrex/SoundChord/releases)
[![License](https://img.shields.io/github/license/808andrex/SoundChord?style=for-the-badge&labelColor=0d1117)](https://github.com/808andrex/SoundChord/blob/main/LICENSE)
[![Downloads](https://img.shields.io/github/downloads/808andrex/SoundChord/total?style=for-the-badge&labelColor=0d1117)](https://github.com/808andrex/SoundChord/releases)
[![Platform](https://img.shields.io/badge/Android-10%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117)](https://github.com/808andrex/SoundChord/releases)

<br/>

[**English**](README.md) · [**Español**](README.es.md)

<br/>

[**Download APK**](#download) · [**Features**](#features) · [**What's New v1.3.1**](#whats-new) · [**Architecture**](#architecture) · [**Credits**](#credits) · [**Privacy**](#privacy) · [**Disclaimer**](#disclaimer)

</div>

> [!IMPORTANT]
> SoundChord is an independent open-source application and is not affiliated, endorsed, or officially connected with YouTube or Google.

---

<div align="center">

<h1><a id="features"></a>Key Features</h1>

<table>
  <tr>
    <td width="50%" valign="top">

#### Playback & Audio
- **High-Fidelity Streaming & USB DAC** — Search and stream from YouTube Music with support for lossless audio formats (FLAC / Lossless / DSD), bit-perfect USB DAC output with per-device volume memory, and Bluetooth lossless codecs (LDAC, LHDC, aptX Lossless).
- **Global Radio & Custom Stations** — Browse radio stations organized by genre and country with vibrant Apple Music-inspired gradients, automatic mirror server rotation, custom stations, *Liquid Glass* context menus, and recent playback history.
- **AutoMix & Gapless Playback** — Intelligent DJ mixes matching tempo (BPM) and harmonic key with an animated progress bar, crossfade on next/previous track, and automatic pause for albums to preserve original transitions.
- **Music Recognition (Shazam) + History** — Real-time song identification via microphone with persistent local history, instant search, and direct playback.
- **Listen Together Sessions & Google Drive Backups** — Real-time remote playback control across devices and optional cloud backup for your *Replay* history, saved playlists, and settings on Google Drive.
- **Durable Downloads & Offline Scrobbling** — Automatic recovery of queued downloads, embedded metadata, local audio integration, and persistent offline scrobble queue for Last.fm and ListenBrainz.

    </td>
    <td width="50%" valign="top">

#### Experience & Interface
- **Hybrid Editorial Home & Apple Music Integration** — Room-cached hybrid Home screen featuring an animated Hero carousel (*Favorites Mix*, *New Music*, *Personal & Discovery Stations*), daypart editorial shelves, one-tap Apple Music playlist importing, and a live toggle to switch between Editorial and Classic layouts.
- **Dedicated Charts & Moods Explorer** — Country-aware *Explore* tab with *Everyone's Listening To*, *Daily Top 100*, *City Charts*, and dedicated screens for live **Charts** and **Moods & Genres**.
- **"Liquid Glass" Design & iOS-Style Physics** — Translucent floating cards adaptive to Light and Dark themes, edge-to-edge full-screen album/playlist artwork, animated playlist covers, AGSL shared element transitions, and Spotify Canvas support.
- **Home Screen Widgets & Replay Insights** — Redesigned Apple Music / iOS-style widgets and *Summary / Replay* statistics with multi-period filtering (*Weekly*, *Monthly*, *Yearly*, *All Time*).
- **Fast Queue & Playlist Management** — Create and edit playlists with custom cover art picker, unified `+` / `✓` saving with curator preservation, multi-select and swipe gestures in the queue, and circular Shuffle/Autoplay status badge.
- **Time-Synced Lyrics & Verified OTA Updater** — Apple Music-style word-by-word lyrics (LRCLIB, BiniLyrics, Genius) and automatic GitHub Releases update checker with SHA-256 verification and bilingual release notes.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="whats-new"></a>What's New in v1.3.1</h1>

</div>

- **Hybrid Home Screen with Apple Music Editorial Integration:** New Room-cached hybrid Home architecture combining your library and YouTube Music shelves with dynamic daypart shelves, an animated *Top Picks for You* Hero carousel, *Stations for You*, *Playlists for You*, *Essentials*, and a live **Editorial Sections** toggle in Settings to switch between the Editorial and Classic v1.3 layouts without restarting.
- **Redesigned Explore, Live Charts & Moods/Genres Screens:** Country-aware editorial shelves (*Everyone's Listening To*, *Daily Top 100*, *City Charts*, *Updated Playlists*, *Latest Releases*) plus a new *More to Explore* menu leading to dedicated **Charts** (Top 50 Songs, City Charts, Today's Top 100, Top 30 Albums) and **Moods & Genres** screens.
- **Apple Music Playlist Import, Animated Artwork & Unified Library Saving:** Direct search and import of Apple Music editorial playlists with accurate track matching, animated covers and related sections (*Videos*, *More by Artist*, *Featured On*, *You Might Also Like*) on album and playlist views, and quick `+` / `✓` saving with Google Drive backup.
- **Summary / Replay Period Selector & Cleaner Defaults:** Reactive period switching (*Weekly*, *Monthly*, *Yearly*, *All Time*) in *Summary / Replay* excluding live radio and music videos from listening totals, alongside **Full-Screen Album/Playlist Cover** enabled by default for an edge-to-edge layout.
- **Audio Stability, USB DAC & Security (*BitChord v1.10.1*):** Unified external playback controls without queue rebuilds, improved USB DAC buffer underrun recovery and per-device volume memory, Bluetooth lossless codec support, durable download recovery, offline scrobbling queue, and SHA-256 update verification.

---

<div align="center">

<h1><a id="architecture"></a>Architecture & Tech Stack</h1>

</div>

SoundChord is built on a **Kotlin Multiplatform / Android Modular** architecture designed to keep custom features completely decoupled from the playback core:

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, Haze (Glassmorphism), and native AGSL shaders.
- **Audio Engine:** Media3 / ExoPlayer supporting high-resolution audio processing, bit-perfect USB DAC output, AutoMix, dynamic crossfade, gapless playback, and remote playback sessions.
- **Modular Structure:**
  - `:app` — Android entry point, main navigation, widgets, Google Drive backup integration, SHA-256 verified OTA updater, and platform-specific implementations.
  - `:shared` & `:sharedUi` — Shared business logic, editorial API clients, player UI components, animations, multiplatform resources, and domain models.
  - `:soundchord:features` — Dedicated feature module for SoundChord-exclusive functionality (*Radio Browser & Stations*, *Shazam & History*, *Liquid Glass* dialogs, and *Audio Output* switcher).

---

<div align="center">

<h1><a id="download"></a>Download (Version 1.3.1)</h1>

<a href="https://github.com/808andrex/SoundChord/releases/latest" target="_blank" rel="noopener noreferrer"><img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/supported/android/cozy.svg" alt="Download SoundChord for Android" height="55"/></a>

Get the official signed APK from the [GitHub Releases](https://github.com/808andrex/SoundChord/releases/latest) page (choose **`arm64-v8a`** for modern Android devices, or **`universal`** if you are unsure of your device architecture).

### ⚠️ Installation Note (Play Protect)

When installing the APK for the first time outside of Google Play, Android may display an *"Unrecognized app / Play Protect recommends scanning"* prompt because each release generates a unique digital signature:

1. Tap **Scan app** to complete Google's automatic security verification (recommended).
2. If you prefer to bypass scanning, tap **More details** and select **Install anyway**.

*SoundChord is 100% safe, open-source, and contains zero commercial trackers.*

</div>

---

<div align="center">

<h1><a id="credits"></a>Credits & Origin</h1>

SoundChord is a modular fork developed by [808andrex](https://github.com/808andrex), originally based on the open-source project **BitChord** by [kushagrasinghx](https://github.com/kushagrasinghx).

Special thanks to the open-source developer community and projects that make this player possible.

</div>

---

<div align="center">

<h1><a id="privacy"></a>Privacy</h1>

SoundChord stores your *Replay* history, downloads, and preferences locally on your device. Optional Google Drive backups strictly use the restricted `drive.appdata` (`https://www.googleapis.com/auth/drive.appdata`) scope to store backups exclusively in the application's hidden private folder (`appDataFolder`), with no access to your personal files.

For more details, read the full [Privacy Policy (`PRIVACY.md`)](https://github.com/808andrex/SoundChord/blob/main/PRIVACY.md).

</div>

---

<div align="center">

<h1><a id="disclaimer"></a>Legal Disclaimer</h1>

SoundChord is an open-source audio client developed strictly for educational and personal research purposes.

- **No File Hosting:** SoundChord does not host or distribute copyrighted audio files. It operates exclusively as a client to index your local music library or stream content via public APIs and sources.
- **Copyleft License:** Released under the **GNU General Public License v3.0 (GPLv3)**.

</div>
