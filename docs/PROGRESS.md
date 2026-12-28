# AEX TV OS — Progress & Changelog

## Current Status
- **Active Release**: `AEX TV OS 1.0` running live on ZTE B860H v1.1 (`192.168.1.10:5555`).
- **Verified Metrics**:
  - Cold boot to Home: **13.1s** (`boot_progress_enable_screen: 13176 ms`).
  - Available RAM at idle: **553–573 / 904 MB** (`swappiness=80`, ZTE `SettingsService` & `SubTitleService` disabled at boot, honest Active/Cache/Available breakdown).
  - Free `/system`: **~54 MB**; Free `/data`: **~4.2 GB**.
  - Installed visible apps: **AEXTube**, **AEX Settings** (with **AEX Launcher** as Home). Zero bloatware, zero third-party root apps.

## Milestones
- [x] Rescued bootlooping ZTE B860H v1.1, backed up factory bootloader/boot/TWRP, verified clean eMMC boot.
- [x] Built ultra-clean Android 6.0.1 stock-core ROM with +56 MB `/system` headroom and fast ~13s boot.
- [x] Created authentic AEX TV branding (solid `#070a10` splash `4:4:4`, 24fps infinite-spinner bootanimation, solid wallpaper).
- [x] Built **AEX Launcher v2.1** (`37 KB`, Apple TV / tvOS style, 16:10 vivid full-bleed cards, adaptive backdrop, bilingual EN/ID).
- [x] Updated system trust store with 112 Mozilla 2026 Root CAs (fixing HTTPS/Let's Encrypt for **AEXTube** & modern streaming).
- [x] Built native C **AEX Root (`aexsu`/`aexsud`)** replacing SuperSU completely.
- [x] Overhauled **AEX Settings v2.0** (`57 KB`, tvOS floating minimalist UI, 100% custom AEX Midnight modals, Locked Active Tab D-pad routing, visual toggle switches, full Amlogic HDMI scaler sync + live interactive overscan overlay, async Apps list w/ icons, instant live Timezone via `service call alarm 3`, persistent ADB Wi-Fi, honest 3-segment RAM meter + Free Memory action) & applied safe RAM tuning — **live-verified via STB screenshots**.
- [x] Reorganized workspace into modular multi-device layout, freed >1.5 GB obsolete files, added docs & Git repo.

## Changelog
| Date | Summary |
|---|---|
| 2026-12-29 | Eliminated 100% of pill badges across **AEX Settings** (replaced with clean right-aligned typography + subtle `›` chevrons & modern rectangular switches) — live-verified on STB screenshots (`Network` & `System`). |
| 2026-12-29 | Live-verified **Network v2.2** on STB via screenshots & fixed 3 real-device bugs caught live: real `wlan0` MAC (`58:5F:F6:3B:BA:00` replacing Android 6 `02:00:00:00:00:00`), real IPv4 `Subnet Mask` (`255.255.255.0`), and fixed-width centered `500dp` password modal above IME keyboard. |
| 2026-12-29 | Deep Network UI/UX & engine hardening (**AEX Settings v2.2**, `69 KB`): added real-time Wi-Fi/Ethernet `BroadcastReceiver` (live phases + wrong-password detection), Wi-Fi & Ethernet Hero Cards + full details modal (`NetworkModals`), crisp vector signal arcs & padlock (`NetworkIcons`), Saved network menu, Add Hidden Network, inline password validation before dismiss, and focus-safe `runFocusSafeSlotUpdate`. |
| 2026-12-29 | Surgical focus hardening (**AEX Settings v2.1**): fixed `removeAllViews()` focus-teleport bug with Focus Parking View + `isRendering` guard, replaced FocusFinder with deterministic `dispatchKeyEvent` D-pad routing, in-place async Wi-Fi slot, clamped `AexDialog` focus chains — live stress-tested on Apps/Language/Clean Memory with zero focus jumps. |
| 2026-12-29 | Shipped & live-verified **AEX Settings v2.0** (`57 KB`) + safe RAM optimization (`553–573 MB` available): tvOS floating UI, custom Midnight modals (`AexDialog`), Locked Active Tab D-pad, live interactive overscan (`OverscanOverlay`), Amlogic HDMI scaler fix, async Apps w/ icons, instant Timezone (`service call alarm 3`), ZTE `SettingsService` & `SubTitleService` disabled at boot, zRAM `swappiness=80`, 3-segment RAM meter + Free Memory button. |
| 2026-12-29 | Deployed & live-verified hardened AEX TV OS 1.0 on B860H v1.1: confirmed `aexsu` exit-code propagation (`RC=0`/`RC=1`, `252 KB` RSS), `/system` `ro` mount, `13.5s` boot, and switched Android 6 Wi-Fi scan fallback from missing `wpa_cli` to `dumpsys wifi` (live screenshot verified nearby SSIDs). |
| 2026-12-29 | Completed AEX TV OS 1.0 hardening pass: fixed `aexsud` `SIGCHLD` exit-code bug, added PID reload, strict `packages.list` check, shell-injection validators, `wpa_cli` Wi-Fi scan fallback, 10s HDMI auto-revert + boot persistence, destructive confirmations, focus preservation, and atomic OTA `mv` + `/system` `ro` remount. |
| 2026-12-29 | Launched modular AEX TV OS 1.0 repo: added native C `aexsu`, `AEX Settings v1.0`, bilingual `AEX Launcher v2.1`, 2026 Root CAs, cleaned >1.5 GB legacy files, created context docs. |
| 2026-12-28 | Rescued B860H v1.1 bootloader, built clean base ROM, calibrated AEX branding & `4:4:4` splash, installed AEXTube. |
