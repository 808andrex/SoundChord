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

[**Download APK**](#download) · [**Features**](#features) · [**What's New v1.3.2**](#whats-new) · [**Architecture**](#architecture) · [**Credits**](#credits) · [**Privacy**](#privacy) · [**Disclaimer**](#disclaimer)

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
- **Global Radio & Custom Stations** — Browse radio stations organized by genre and country with vibrant Apple Music-inspired gradients, automatic mirror server rotation, custom stations, *Liquid Glass* context menus, and smooth, conflict-free search scrolling.
- **AutoMix & Gapless Playback** — Intelligent DJ mixes matching tempo (BPM) and harmonic key with an animated progress bar, crossfade on next/previous track, and automatic pause for albums to preserve original transitions.
- **Music Recognition (Shazam) + History** — Real-time song identification via microphone with persistent local history, instant search, and direct playback.
- **Listen Together Sessions & Google Drive Backups** — Real-time remote playback control across devices and optional cloud backup for your *Replay* history, saved playlists, and settings on Google Drive.
- **Durable Downloads & Offline Scrobbling** — Automatic recovery of queued downloads, embedded metadata, local audio integration, and persistent offline scrobble queue for Last.fm and ListenBrainz.

    </td>
    <td width="50%" valign="top">

#### Experience & Interface
- **Hybrid Editorial Home & SWR-Cached Explore** — Instant, flicker-free loading backed by Room and *Stale-While-Revalidate* caching, featuring an animated Hero carousel (*Replay '26*, *Favorites Mix*, *New Music*, *Personal & Discovery Stations*), country-aware *Explore* shelves, and dedicated **Charts** and **Moods & Genres** screens.
- **Dual Library Layouts (Apple Music & Classic)** — Live toggle in Settings to switch between SoundChord's classic Library and a clean Apple Music-style Library with categorized navigation, *Liquid Glass* quick actions (create playlist & Spotify/Apple Music import), and a chronological *Recently Added* grid.
- **SoundChord Replay '26 & Year-in-Review** — Interactive annual summary with an animated Hero card, dedicated Replay 2026 screen (*Golden Hour*, top songs, real individual artist photos), and one-tap saving to Library & Drive with static or animated covers.
- **"Liquid Glass" Design & iOS-Style Physics** — Translucent floating cards adaptive to Light and Dark themes, edge-to-edge full-screen album/playlist artwork, animated playlist covers, AGSL shared element transitions, and Spotify Canvas support.
- **Fast Queue & Drag-and-Drop Playlist Management** — Create, edit, and reorder songs via drag-and-drop in user playlists, filter official audio tracks when adding songs, and save playlists with unified `+` / `✓` controls.
- **Time-Synced Lyrics & Verified OTA Updater** — Apple Music-style word-by-word lyrics (LRCLIB, BiniLyrics, Genius) and automatic GitHub Releases update checker with SHA-256 verification and bilingual release notes.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="whats-new"></a>What's New in v1.3.2</h1>

</div>

- **SoundChord Replay '26 (Interactive Year-in-Review):** Debuts an animated *Replay '26* Hero card on Home and Explore with daily rotation, a quick-access Home pill, remote feature-flag control, a dedicated Replay 2026 screen (*Golden Hour*, personal rankings, and *Top Songs of 2026*), and one-tap saving to Library & Google Drive with static or animated covers.
- **Alternative Apple Music-Style Library Layout:** New live toggle in Settings to switch in real time between the Classic SoundChord Library and an Apple Music-style layout featuring a clean vertical category list, conditional rows (*Spotify*, *Cached*, *Favorite Stations*), *Liquid Glass* quick action buttons, and a chronological *Recently Added* grid.
- **Persistent SWR Caching & Better Artwork Resolution:** Added *Stale-While-Revalidate* caching for instantaneous **Explore** loading, dynamic daily ordering in *Daily Top 100*, complete song *Mixes*, real individual artist photos in Replay's *Top Artists*, and strict official artwork/curator preservation on featured Hero playlists.
- **Drag-and-Drop Playlist Reordering & Cleaner Track Picker:** Connected the dedicated drag-and-drop **Reorder Songs** screen for user playlists, restricted the **Add to Playlist** picker to editable user-owned lists, hid edit options on read-only playlists (*Replay '26* and *Apple Music*), and filtered out music videos in **Add Songs**.
- **UI Responsiveness & Radio Search Scroll Fixes:** Eliminated UI freezes (*ANR*) in the new Apple Music-style Library by moving disk I/O and state assembly off the main thread, and removed the *Pull-to-Refresh* gesture conflict when scrolling through **Radio** search results.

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

<h1><a id="download"></a>Download (Version 1.3.2)</h1>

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
