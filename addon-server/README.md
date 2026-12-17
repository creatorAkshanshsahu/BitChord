# AetherWave Add-on Source Server

Standalone Go HTTP server implementing the **AetherWave / Open Add-on Protocol** (`/manifest.json`, `/search?q=`, `/stream/{id}`).

Note: The **AetherWave Android app** already bundles an on-device **Embedded Add-on Hub** (`EmbeddedAddonServer`) on local loopback (`127.0.0.1`), so built-in Add-on Sources (*Audius 320k*, *Internet Archive Lossless FLAC*, and *Hi-Quality AAC*) work out-of-the-box with zero external server required. Use this standalone server whenever you want to deploy a shared HTTPS Add-on endpoint on Render, Fly.io, Cloudflare, or Docker.

## Endpoints

| Base URL | Description |
|---|---|
| `https://<your-host>/manifest.json` | Unified Lossless FLAC + 320 kbps Cloud Hub |
| `https://<your-host>/archive/manifest.json` | Internet Archive Lossless FLAC / 320k catalog |
| `https://<your-host>/audius/manifest.json` | Audius 320 kbps open music network |
| `https://<your-host>/health` | Health check |

## Run Locally

```bash
PORT=8787 go run .
```

Then paste `https://<your-host>` (or `http://<lan-ip>:8787` on `AetherWave Dev`) into **Settings → Sources → Add Addon**.
