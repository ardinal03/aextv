# AEX TV OS — Progress & Changelog

## Current Status
- **Active Release**: `AEX TV OS 1.0` running live on ZTE B860H v1.1 (`192.168.1.10:5555`).
- **Verified Metrics**:
  - Cold boot to Home: **12.8s** (`boot_progress_enable_screen: 12821 ms`).
  - Free RAM at idle: **~540 / 904 MB**.
  - Free `/system`: **~54 MB**; Free `/data`: **~4.2 GB**.
  - Installed visible apps: **AEXTube**, **AEX Settings** (with **AEX Launcher** as Home). Zero bloatware, zero third-party root apps.

## Milestones
- [x] Rescued bootlooping ZTE B860H v1.1, backed up factory bootloader/boot/TWRP, verified clean eMMC boot.
- [x] Built ultra-clean Android 6.0.1 stock-core ROM with +56 MB `/system` headroom and fast ~13s boot.
- [x] Created authentic AEX TV branding (solid `#070a10` splash `4:4:4`, 24fps infinite-spinner bootanimation, solid wallpaper).
- [x] Built **AEX Launcher v2.1** (`37 KB`, Apple TV / tvOS style, 16:10 vivid full-bleed cards, adaptive backdrop, bilingual EN/ID).
- [x] Updated system trust store with 112 Mozilla 2026 Root CAs (fixing HTTPS/Let's Encrypt for **AEXTube** & modern streaming).
- [x] Built native C **AEX Root (`aexsu`/`aexsud`)** replacing SuperSU completely.
- [x] Built **AEX Settings v1.1** (`45 KB`) & **AEX Launcher v2.2** (`37 KB`) + completed & **live-verified** full AEX TV OS 1.0 hardening pass on STB (`192.168.1.10:5555`): `aexsu` `RC=0/1` exit codes, PID daemon (`252 KB` RSS), `/system` `ro`, `13.5s` boot, live Wi-Fi scan (`dumpsys wifi` fallback showing nearby SSIDs), 10s HDMI auto-revert & persistence, destructive confirmations, atomic OTA swaps.
- [x] Reorganized workspace into modular multi-device layout, freed >1.5 GB obsolete files, added docs & Git repo.

## Changelog
| Date | Summary |
|---|---|
| 2026-12-29 | Deployed & live-verified hardened AEX TV OS 1.0 on B860H v1.1: confirmed `aexsu` exit-code propagation (`RC=0`/`RC=1`, `252 KB` RSS), `/system` `ro` mount, `13.5s` boot, and switched Android 6 Wi-Fi scan fallback from missing `wpa_cli` to `dumpsys wifi` (live screenshot verified nearby SSIDs). |
| 2026-12-29 | Completed AEX TV OS 1.0 hardening pass: fixed `aexsud` `SIGCHLD` exit-code bug, added PID reload, strict `packages.list` check, shell-injection validators, `wpa_cli` Wi-Fi scan fallback, 10s HDMI auto-revert + boot persistence, destructive confirmations, focus preservation, and atomic OTA `mv` + `/system` `ro` remount. |
| 2026-12-29 | Launched modular AEX TV OS 1.0 repo: added native C `aexsu`, `AEX Settings v1.0`, bilingual `AEX Launcher v2.1`, 2026 Root CAs, cleaned >1.5 GB legacy files, created context docs. |
| 2026-12-28 | Rescued B860H v1.1 bootloader, built clean base ROM, calibrated AEX branding & `4:4:4` splash, installed AEXTube. |
