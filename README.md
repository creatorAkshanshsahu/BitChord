<div align="center">

<br/>

<img src="Logo.png" alt="AetherWave app icon" width="180" />

# AetherWave

### Spatial Cyber-Glass Hi-Res Music Client for Android

<br/>

<img src="Banner.png" alt="AetherWave banner" width="100%" />

</div>

---

## Highlights

- **Spatial Cyber-Glass UI** — Deep obsidian-indigo spatial dark theme, ambient aurora glass refraction, floating Liquid Glass navigation, plus selectable **Spatial**, **AMOLED**, **Light**, and **System** modes.
- **Built-in Add-on Source Hub (`EmbeddedAddonServer`)** — Pre-configured on-device Add-on Sources speaking `/manifest.json`, `/search`, and `/stream/{id}` (*AetherWave Audius 320k*, *AetherWave Archive Lossless FLAC*, and *AetherWave Hi-Quality AAC*), plus full support for custom HTTPS Add-on servers, QuickJS Module Indexes, WebDAV, and SMB shares.
- **Standalone Cloud Add-on Server (`addon-server/`)** — Deployable Go HTTP Add-on Server for Render, Docker, Fly.io, or LAN hosting.
- **Full Integrations**
  - **Google / YouTube Music** account sign-in & channel profiles
  - **Spotify** playlist & Liked Songs sync + animated Canvas artwork
  - **Discord Rich Presence** with live track, artwork, progress, and Hi-Res codec stats
  - **Last.fm & ListenBrainz** durable scrobbling with in-app API Key & Shared Secret configuration
  - **Listen Together (`backend/`)** synchronized live party listening (`aetherwave://party` & custom party server support)
  - **10+ Word-Synced Lyrics Providers** (`LRCLIB`, `BetterLyrics`, `BiniLyrics`, `LyricsPlus`, `SimpMusic`, `Unison`, `Megalobiz`, `KuGou`, `lrc.red`, `Genius`)
- **Audiophile Playback Engine** — Hi-Res FLAC/ALAC/DSD, Neural Beat-Matched Automix, gapless crossfade, parametric/graphic equalizer, and bit-perfect USB DAC exclusive output.

## Build Android APK

```bash
# Signed installable benchmark/release-optimized APK or Prod Debug APK:
./gradlew :app:assembleProdDebug -Pbitchord.bundleWear=false
```

## License

Licensed under the **GNU General Public License v3.0 (GPLv3)** — built upon the open-source [BitChord](https://github.com/kushagrasinghx/BitChord) architecture. See [LICENSE](LICENSE) for details.
