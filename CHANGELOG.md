# Changelog — AEX TV OS

All notable releases of **AEX TV OS** (AEX Ecosystem) are documented in this file.

## [1.0.0] - 2026-12-31

Initial public open-source release of **AEX TV OS** for legacy 1 GB RAM Android TV set-top boxes (hero target: ZTE ZXV10 B860H v1.1 / Amlogic S905X).

### Added
- **AEX Launcher v3.0 (`com.aex.tv.launcher`, Pure Kotlin + R8, ~237 KB):**
  - 5 TV Activities: Home (`Beranda`), All Apps (`All / Recent / A-Z`), App Info (`Open / Force Stop / Clear Cache / Uninstall`, Pin & Auto-Boot switches), Live RAM Monitor (`/proc/meminfo`, ZRAM, S905X SoC temp, running app killer), and Local APK Installer (`/sdcard` & USB).
  - 3-tier `BannerManager` (`320x180 RGB_565`, `2.5 MB` LRU + WebP disk cache), lossless Bayer-dithered `1280x720` WebP backdrop (`bg_aexdeck.webp`), and `PowerMenuDialog`.
- **AEX Settings v3.0 (`com.aex.tv.settings`, Pure Kotlin + R8, ~253 KB):**
  - 6-tab TV settings shell with deterministic D-Pad focus routing and Focus Parking.
  - Sub-screens for Network Diagnostics & DNS switching (Cloudflare/Google/AdGuard), HDMI Calibration & live Overscan overlay (with 10s revert safety), Storage & Cache cleaner, IR Remote Button Mapper, and offline/USB `aex_ota*.zip` SHA-256 OTA updater.
  - Live bilingual EN/ID switch (`persist.sys.aex_lang`), instant Timezone (`service call alarm 3`), persistent ADB Wi-Fi, and built-in AEX Root policy controls.
- **Native AEX Root (`aexsu` / `aexsud` v1.1, Static ARMv7 C, 336 KB VmRSS):**
  - Pre-fork `SO_PEERCRED` peer authentication, `MAX_WORKERS=8`, `O_NOFOLLOW + fstat` checks, `/proc/pid/comm` verification, and exact exit-code propagation.
- **B860H v1.1 ROM & Tooling:**
  - Modular offline ext4 ROM builder (`devices/b860h-v1/build-rom.sh`), USB 2 flasher (`flash-rom.sh` preserving `irremote_update`), Wi-Fi ADB OTA deployer (`scripts/deploy-ota.sh`), 112-cert Mozilla Root CA updater (`scripts/update-stb-cacerts.sh`), and `loader.sh` v3 wiring for Zero-GMS Android 6 TV apps.
  - GitHub Actions CI, Pages, and Release workflows (`AEXLauncher.apk`, `AEXSettings.apk`, `aexsu`, `SHA256SUMS.txt`), Dependabot, Issue/PR templates, and interactive GitHub Pages showcase (`site/`).

### Hardened
- Replaced hardcoded keystore credentials in `scripts/build-apps.sh` with environment variable signing (`AEXTV_KEYSTORE_PATH/PASSWORD/ALIAS`) and an ephemeral debug keystore fallback for local/CI builds.
- Made `scripts/build-aex-su.sh` and `scripts/build-apps.sh` auto-detect installed Android SDK/NDK/JDK/Kotlin paths cleanly across local machines and GitHub Actions runners.
