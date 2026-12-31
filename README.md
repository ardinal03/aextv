<div align="center">

<p align="center">
  <img src="site/assets/readme-banner.png" alt="AEX TV OS - Custom Android TV OS for Legacy 1 GB RAM STBs" width="100%" />
</p>

**Turn a dusty 1 GB RAM ISP set-top box into a fast, ad-free Android TV box. 13.1-second cold boot, Kotlin Launcher & Settings, built-in C root daemon, and modern 2026 HTTPS certs.**

[![Website](https://img.shields.io/badge/Showcase-v1.0.0-22C55E?style=flat)](https://ardinal03.github.io/aextv/)
[![Release](https://img.shields.io/badge/Release-v1.0.0-4F8CFF?style=flat)](https://github.com/ardinal03/aextv/releases/latest)
[![Target](https://img.shields.io/badge/Target-ZTE%20B860H%20v1.1%20%C2%B7%201%20GB%20RAM-38BDF8?style=flat)](docs/DEVICE_B860H_V1.md)
[![Stack](https://img.shields.io/badge/Stack-Kotlin%20R8%20%C2%B7%20Static%20C%20%C2%B7%20AOSP%206-7F52FF?style=flat)](docs/ARCHITECTURE.md)
[![CI](https://github.com/ardinal03/aextv/actions/workflows/ci.yml/badge.svg)](https://github.com/ardinal03/aextv/actions/workflows/ci.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-F59E0B?style=flat)](LICENSE)

</div>

---

Old ISP Android 6 set-top boxes like the **ZTE ZXV10 B860H v1.1** (Amlogic S905X, 1 GB RAM) usually end up in a drawer because of carrier middleware, expired SSL certificates, and sluggish launchers. **AEX TV OS** strips out the carrier bloat, ships pure-Kotlin R8 system apps (`AEX Launcher` and `AEX Settings`), replaces third-party root managers with a `336 KB` static C daemon (`aexsu`), and bundles 112 up-to-date Mozilla Root CAs so modern streaming apps like [AEXTube](https://github.com/ardinal03/aextube) and SmartTube run smoothly out of the box.

> Interactive showcase & Stock ROM vs AEX TV OS comparison: [https://ardinal03.github.io/aextv/](https://ardinal03.github.io/aextv/)

---

## Live-Verified Metrics (ZTE B860H v1.1 · 1 GB RAM)

| Metric | Measured Result | Notes |
| :--- | :--- | :--- |
| **Cold Boot to Home** | `13.1 s` | `boot_progress_enable_screen: 13176 ms`, zero carrier middleware |
| **Available RAM at Idle** | `553 - 573 / 904 MB` | `ro.config.low_ram=true`, `swappiness=80`, Bluetooth kept enabled |
| **AEX Launcher v3.0** | `~237 KB` APK · `29.0 MB` live PSS | Pure Kotlin + R8, 3-Tier `320x180 RGB_565` banner cache (`2.5 MB` LRU) |
| **AEX Settings v3.0** | `~253 KB` APK | Pure Kotlin + R8, 6-tab TV settings shell, deterministic D-Pad router |
| **AEX Root (`aexsud` v1.1)** | `336 KB` VmRSS | Statically linked ARMv7 C daemon, pre-fork `SO_PEERCRED`, `MAX_WORKERS=8` |
| **System Trust Store** | `112` Root CAs | Current Mozilla CA bundle (`ISRG Root X1/X2`, `GTS Root R1-R4`, etc.) |
| **Free Storage Headroom** | `~62 MB` `/system` · `~4.2 GB` `/data` | Safe debloat of 11 mobile-only packages + dead PicoTTS voices |

---

## Key Components

- **AEX Launcher v3.0 (`com.aex.tv.launcher`, 5 Activities)**
  - Home (`Beranda`) with live focus hero and 4-column 16:9 app grid, All Apps (`All / Recent / A-Z`), App Info (`Open / Force Stop / Clear Cache / Uninstall`, Pin & Auto-Boot toggles), live RAM Monitor (`/proc/meminfo`, ZRAM, S905X SoC temp, running app killer), Local APK Installer (`/sdcard` & USB), and Power Menu (`Sleep / Restart / Power Off`).
  - Uses a 3-tier `BannerManager` (`320x180 RGB_565`, WebP disk cache) and lossless Bayer-dithered `1280x720` WebP backdrop (`bg_aexdeck.webp`) to eliminate gradient banding on older TVs.

- **AEX Settings v3.0 (`com.aex.tv.settings`, 6-Tab Rail + Sub-Screens)**
  - **Network & Diagnostics:** Real-time Wi-Fi/Ethernet status, `dumpsys wifi` scan fallback for Android 6, real `wlan0` MAC & IPv4 subnet mask, live ping parser, and Cloudflare/Google/AdGuard DNS switcher.
  - **Display & HDMI Calibration:** Visual safe-area overscan overlay (`90%-100%`), sorted EDID modes with 10-second auto-revert safety modal, and HDMI-CEC controls.
  - **Storage, Remote & OTA:** eMMC usage bar with per-app/batch cache cleaner, live IR keycode tester & TV/F1-F4 shortcut mapper, offline/USB `aex_ota*.zip` SHA-256 updater, live bilingual EN/ID switch (`persist.sys.aex_lang`), instant timezone (`service call alarm 3`), persistent ADB Wi-Fi, and built-in AEX Root policy.

- **Native AEX Root (`native/aex-su/aexsu.c`)**
  - Statically linked ARMv7a API 23 C daemon (`aexsud`) + client (`aexsu`) with pre-fork `SO_PEERCRED` peer authentication, `O_NOFOLLOW + fstat` checks, `MAX_WORKERS=8`, `/proc/pid/comm` verification, and exact exit-code propagation. Zero third-party root app bloat.

- **Modular Device Profiles & Zero-GMS TV Suite**
  - Offline ext4 ROM builder (`devices/b860h-v1/build-rom.sh`) and USB 2 burning-mode flasher (`flash-rom.sh`, preserving `irremote_update` in U-Boot env).
  - Pre-wires a tested Zero-GMS Android 6 (`armeabi-v7a`) TV app suite via `loader.sh` v3: [AEXTube](https://github.com/ardinal03/aextube), SmartTube (`libcronet` omitted + OkHttp seeded to avoid Android 6 `SIGABRT`), LeanKey Keyboard (default TV IME), Aptoide TV, Nova Video Player, Jellyfin TV, Material Files, and TV Bro.

---

## Architecture

```text
├── apps/
│   ├── aex-launcher/        # Pure Kotlin + R8 TV Launcher (5 Activities, 3-Tier BannerManager)
│   └── aex-settings/        # Pure Kotlin + R8 TV Settings (6-Tab shell, HDMI, DNS, Remote, OTA)
├── native/aex-su/           # Statically-linked C root daemon (aexsu / aexsud v1.1)
├── devices/b860h-v1/        # ZTE ZXV10 B860H v1.1 ROM builder & USB flasher (base/*.img kept local)
├── assets/                  # Branding generator (logo_aex.img, bootanimation.zip, wallpaper)
├── scripts/                 # build-aex-su.sh, build-apps.sh, deploy-ota.sh, update-stb-cacerts.sh
├── site/                    # Static GitHub Pages showcase (https://ardinal03.github.io/aextv/)
├── AGENTS.md                # Agent context router, hardware safety & UI guardrails
└── docs/                    # Architecture, device specs, codebase map, UI spec & progress log
```

---

## Building & Deploying

> **Note on proprietary stock images:** Stock factory partitions (`devices/b860h-v1/base/*.img`, `backup/`) are strictly excluded via `.gitignore` and are never distributed in this repository. GitHub Releases publish only the open-source components (`AEXLauncher.apk`, `AEXSettings.apk`, `aexsu`, and `SHA256SUMS.txt`).

### Build Open-Source Components Locally

**Requirements:** JDK 21, Kotlin compiler (`kotlinc`), Android SDK (`build-tools`, `platforms/android-36`, Android NDK), Python 3 + Pillow.

```bash
# 1. Build statically-linked native root binary -> assets/out/aexsu
bash scripts/build-aex-su.sh

# 2. Build & sign R8 Kotlin APKs -> assets/out/{AEXLauncher,AEXSettings}.apk
# (Uses an ephemeral debug key if apps/aex-tv.jks is absent; or pass AEXTV_KEYSTORE_PATH/PASSWORD)
bash scripts/build-apps.sh

# 3. Deploy live OTA update to an STB over Wi-Fi ADB
bash scripts/deploy-ota.sh 192.168.1.10
```

### Build & Flash Full B860H v1.1 ROM (Requires Your Own Stock Base Dump)

```bash
# Place your device's stock base images in devices/b860h-v1/base/, then:
sudo bash devices/b860h-v1/build-rom.sh

# Flash via Amlogic USB 2 burning mode (preserves irremote_update in U-Boot)
bash devices/b860h-v1/flash-rom.sh
```

---

## Documentation

See also [CHANGELOG.md](CHANGELOG.md), [SECURITY.md](SECURITY.md), and [CONTRIBUTING.md](CONTRIBUTING.md).

| Document | Description |
| :--- | :--- |
| [AGENTS.md](AGENTS.md) | Context router, hardware safety rules & UI guardrails |
| [docs/INDEX.md](docs/INDEX.md) | Index across all architecture, device, and UI docs |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | System contracts, root IPC, boot chain & OTA flow |
| [docs/CODEBASE_MAP.md](docs/CODEBASE_MAP.md) | File-by-file map of Launcher, Settings, `aexsu`, and device scripts |
| [docs/DEVICE_B860H_V1.md](docs/DEVICE_B860H_V1.md) | ZTE B860H v1.1 (Amlogic S905X, Kernel 3.14.29) hardware notes & app compatibility |
| [docs/UI_DESIGN_SPEC.md](docs/UI_DESIGN_SPEC.md) | Dark Precision TV design tokens, typography & D-Pad focus specs |
| [docs/PROGRESS.md](docs/PROGRESS.md) | Live-verified STB metrics, milestones & engineering log |

---

## Part of the AEX Ecosystem

Small, local-first tools built for daily Android and Ubuntu GNOME workflows under [ardinal03.github.io](https://ardinal03.github.io/) — headlined by **Gekka**. No accounts, no cloud relays, no subscription nags.

| Project | What it does | Stack | Showcase |
|---|---|---|---|
| **[Gekka](https://github.com/ardinal03/gekka)** *(featured)* | **100% offline film & digicam camera studio with 17 bundled 3D LUTs and 4K 60fps Live-LUT video for Galaxy flagships** | Kotlin · Camera2 · OpenGL ES | [ardinal03.github.io/gekka](https://ardinal03.github.io/gekka/) |
| **[AEXDeck](https://github.com/ardinal03/aexdeck)** | Turn an Android phone/tablet into a LAN control deck for Ubuntu GNOME | Go · Kotlin · GTK3 | [ardinal03.github.io/aexdeck](https://ardinal03.github.io/aexdeck/) |
| **[AEXFan](https://github.com/ardinal03/aexfan)** | Linear ACPI EC fan curves, thermal guard, and native GTK4 dashboard for HP OMEN on Linux | Python · GTK4 · systemd | [ardinal03.github.io/aexfan](https://ardinal03.github.io/aexfan/) |
| **[AEXPack](https://github.com/ardinal03/aexpack)** | Find and safely clean Snap, APT, and Flatpak storage bloat on Ubuntu GNOME | Python · GTK4 · Polkit | [ardinal03.github.io/aexpack](https://ardinal03.github.io/aexpack/) |
| **[AEXTube](https://github.com/ardinal03/aextube)** | 6 MB client-only IPTV player for Android TV and 1 GB RAM STBs with LAN QR playlist upload | Kotlin · Compose TV · Media3 | [ardinal03.github.io/aextube](https://ardinal03.github.io/aextube/) |
| **AEX TV OS** *(this repo)* | Fast, ad-free custom Android TV OS for legacy 1 GB RAM STBs (ZTE B860H v1.1) | Kotlin · C · AOSP 6 | [ardinal03.github.io/aextv](https://ardinal03.github.io/aextv/) |

---

## License

Licensed under the [GNU General Public License v3.0 (GPL-3.0)](LICENSE). Copyright (c) 2026 **ardinal03** (AEX Ecosystem).
