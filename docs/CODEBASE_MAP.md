# Codebase Map

## Apps (`apps/`)
| Path | Status | Responsibility |
|---|---|---|
| `apps/aex-launcher/AndroidManifest.xml` | `[ACTIVE]` | Default `HOME` / `LEANBACK_HOME` manifest (`com.aex.tv.launcher`, v3.0, 5 Activities) |
| `apps/aex-launcher/src/.../LauncherActivity.kt` | `[ACTIVE]` | Stitch Beranda: topbar, live Hero focus, 4-col 16:9 Pinned/All Apps & live remote shortcut execution |
| `apps/aex-launcher/src/.../AllAppsActivity.kt` | `[ACTIVE]` | Stitch Semua Aplikasi: breadcrumb topbar, focused header, sort tabs (All/Recent/A–Z), `+ Pasang APK` CTA |
| `apps/aex-launcher/src/.../AppInfoActivity.kt` | `[ACTIVE]` | Stitch Info Aplikasi: 5:7 split, Open/Force Stop/Clear Cache/Uninstall modal, async storage, Pin & Auto-Boot switches |
| `apps/aex-launcher/src/.../RamMonitorActivity.kt` | `[ACTIVE]` | Stitch Monitor RAM: live `/proc/meminfo`, ZRAM, SoC temp, Free RAM CTA, Auto-Trim switch, running apps killer |
| `apps/aex-launcher/src/.../ApkInstallerActivity.kt` | `[ACTIVE]` | Stitch Pemasang APK Lokal: scans `/sdcard` & USB, parses APK metadata, root sideload w/ confirmation modal |
| `apps/aex-launcher/src/.../PowerMenuDialog.kt` | `[ACTIVE]` | Stitch Menu Daya centered modal: Sleep/Standby, Restart, Power Off via `aexsu` |
| `apps/aex-launcher/src/.../TvAppCardView.kt` | `[ACTIVE]` | 16:9 (`aspect-video`) tile bound asynchronously via `BannerManager` with anti-flicker `boundKey` & `Future` cancel |
| `apps/aex-launcher/src/.../BannerManager.kt` | `[ACTIVE]` | 3-Tier Banner Pipeline (`320×180 RGB_565`, `115.2 KB`/banner): Native TV -> Override -> Synthetic + `2.5 MB` LRU & WebP disk cache |
| `apps/aex-launcher/src/.../AexExecutors.kt` | `[ACTIVE]` | Bounded 2-thread daemon `ExecutorService` + main-thread `Handler` for zero unbounded thread spawning |
| `apps/aex-launcher/res/drawable-nodpi/bg_aexdeck.webp` | `[ACTIVE]` | Lossless 1280×720 Bayer-dithered AEXDeck Blue-Obsidian + Signal Green backdrop image |
| `apps/aex-launcher/src/.../AexDeckBackdropView.kt` | `[ACTIVE]` | Shared static `ARGB_8888` image backdrop renderer (`R.drawable.bg_aexdeck`, zero banding) |
| `apps/aex-launcher/src/.../AexTheme.kt` | `[ACTIVE]` | Stitch Signal Green (`#22C55E`) tokens, hairline panels, switches, circular icon buttons, brand topbar |
| `apps/aex-launcher/src/.../AexIcons.kt` | `[ACTIVE]` | Zero-asset Canvas vector icons (4-bar Wi-Fi, Ethernet, Memory, Settings, Power, Back, Close, Shield, etc.) |
| `apps/aex-launcher/src/.../AexLang.kt` | `[ACTIVE]` | Zero-fork `SystemProperties.get` reflection bilingual EN/ID helper (`persist.sys.aex_lang`) & date formatters |
| `apps/aex-launcher/src/.../AppRepository.kt` | `[ACTIVE]` | Metadata-only `PackageManager` discovery (`versionCode`, `loadAppLabels()`), Leanback launch fallback & prefs |
| `apps/aex-launcher/src/.../AppEntry.kt` | `[ACTIVE]` | Lightweight metadata-only Kotlin data model (`versionCode`, `bannerCacheKey`; zero retained `Drawable`s) |
| `apps/aex-launcher/src/.../ColorExtractor.kt` | `[ACTIVE]` | Lightweight dominant hue extractor (overflow-safe `hashCode and 0x7fffffff` fallback) for synthetic banners |
| `apps/aex-launcher/src/.../SystemStats.kt` | `[ACTIVE]` | Deadlock-free `ProcessBuilder` root runner, `/system/xbin/busybox awk`, `/proc/meminfo`, ZRAM, SoC temp & `ps` |
| `apps/aex-settings/AndroidManifest.xml` | `[ACTIVE]` | System Settings app (`com.aex.tv.settings`, v3.0, 6 Activities, `ACTION_SETTINGS`, `largeHeap=false`) |
| `apps/aex-settings/res/drawable-nodpi/bg_aexdeck.webp` | `[ACTIVE]` | Lossless 1280×720 Bayer-dithered AEXDeck backdrop image (shared style w/ Launcher) |
| `apps/aex-settings/src/.../SettingsActivity.kt` | `[ACTIVE]` | Stitch 2-column Settings shell, 6 category cards (incl. Remote), deterministic D-pad router & Focus Parking |
| `apps/aex-settings/src/.../SettingsTheme.kt` | `[ACTIVE]` | Stitch Signal Green (`#22C55E`) tokens, hairline cards, switches, contextual topbar & focus rows |
| `apps/aex-settings/src/.../AexDeckBackdropView.kt` | `[ACTIVE]` | Shared static `ARGB_8888` WebP backdrop renderer (zero banding) |
| `apps/aex-settings/src/.../SettingsIcons.kt` | `[ACTIVE]` | Crisp vector Canvas icons (4-bar Wi-Fi, padlock, Ethernet, TV, Apps, Tune, Info, Speed, Clean) |
| `apps/aex-settings/src/.../AexDialog.kt` | `[ACTIVE]` | Stitch Signal Green modals (picker, confirm, 10s countdown revert, Wi-Fi password, hidden SSID, details) |
| `apps/aex-settings/src/.../NetworkSection.kt` | `[ACTIVE]` | Live BroadcastReceiver Wi-Fi/Ethernet engine, Hero cards, `dumpsys wifi` scan fallback, real MAC/subnet |
| `apps/aex-settings/src/.../NetworkDiagnosticsActivity.kt` | `[ACTIVE]` | Stitch Diagnostik Jaringan & DNS sub-screen: live Kotlin ping parser + Cloudflare/Google/AdGuard DNS switcher |
| `apps/aex-settings/src/.../DisplaySection.kt` | `[ACTIVE]` | Display & Sound tab: links to HDMI Calibration, Live Overscan, HDMI-CEC & Navigation Sounds toggles |
| `apps/aex-settings/src/.../HdmiCalibrationActivity.kt` | `[ACTIVE]` | Stitch Kalibrasi Layar & HDMI sub-screen: visual safe-area preview, +/- overscan, sorted EDID modes + 10s revert |
| `apps/aex-settings/src/.../OverscanOverlay.kt` | `[ACTIVE]` | Full-screen live interactive HDMI overscan overlay with Signal Green corner brackets (90%–100%) |
| `apps/aex-settings/src/.../AppsSection.kt` | `[ACTIVE]` | Async installed apps list with real icons, Storage Cleaner link & Stitch action modal |
| `apps/aex-settings/src/.../StorageCacheActivity.kt` | `[ACTIVE]` | Stitch Penyimpanan & Bersihkan Cache sub-screen: eMMC bar + per-app & batch safe cache cleaner |
| `apps/aex-settings/src/.../RemoteMappingActivity.kt` | `[ACTIVE]` | Stitch Pemetaan Tombol Remote: live IR keycode tester + TV/F1–F4 shortcut mapper (`/data/misc/aexsu/remote_map.conf`) |
| `apps/aex-settings/src/.../OtaUpdateActivity.kt` | `[ACTIVE]` | Stitch Update Sistem (OTA): build info, offline/USB `aex_ota*.zip` SHA-256 scanner & recovery update trigger |
| `apps/aex-settings/src/.../SystemSection.kt` | `[ACTIVE]` | Bilingual EN/ID live switch, instant Timezone (`service call alarm 3`), ADB Wi-Fi, AEX Root, Power & Legacy fallback |
| `apps/aex-settings/src/.../AboutSection.kt` | `[ACTIVE]` | Honest 3-segment `/proc/meminfo` RAM bar, Free Memory CTA, SoC temp, storage & hardware specs |
| `apps/aex-settings/src/.../AexStrings.kt` | `[ACTIVE]` | Bilingual EN/ID persistence, clock/full-date formatter & live broadcast (`ACTION_LANGUAGE_CHANGED`) |
| `apps/aex-settings/src/.../RootShell.kt` | `[ACTIVE]` | Hardened `su -c` executor + strict pkg/mode/tz/axis/IPv4 validators & UI lifecycle guard |

## Native Subsystem (`native/`)
| Path | Status | Responsibility |
|---|---|---|
| `native/aex-su/aexsu.c` | `[ACTIVE]` | Hardened C `aexsud`/`aexsu` v1.1: pre-fork `SO_PEERCRED` auth, `MAX_WORKERS=8`, `O_NOFOLLOW+fstat`, `SO_SNDTIMEO`, `/proc/pid/comm` check |

## Device Profiles (`devices/`)
| Path | Status | Responsibility |
|---|---|---|
| `devices/b860h-v1/base/` | `[ACTIVE]` | Stock base images (`system.img`, `boot.img`, `logo.img`, `recovery.img`, `conf.img`, `dtb.img`, `build.prop.base`, `init.post_boot.sh`, `busybox`) |
| `devices/b860h-v1/build-rom.sh` | `[ACTIVE]` | Offline ext4 ROM builder (+56 MB headroom, mobile/TTS debloat, built-in No-GMS TV suite: SmartTube/LeanKey/AptoideTV/Nova/MaterialFiles/TVBro, `loader.sh` v3) |
| `devices/b860h-v1/flash-rom.sh` | `[ACTIVE]` | USB 2 burning-mode flasher preserving `irremote_update` |

## Assets, Scripts & Tools
| Path | Status | Responsibility |
|---|---|---|
| `assets/generate-branding.py` | `[ACTIVE]` | Generates Stitch Signal Green `#09090B` 4:4:4 `logo_aex.img`, 24fps sweeping-bar `bootanimation.zip`, solid wallpaper |
| `scripts/build-aex-su.sh` | `[ACTIVE]` | Compiles statically-linked ARMv7a API 23 `assets/out/aexsu` via NDK 28 |
| `scripts/build-apps.sh` | `[ACTIVE]` | Compiles & v1+v2 signs pure-Kotlin+R8 `AEXLauncher.apk` (`237 KB`) & `AEXSettings.apk` (`253 KB`) with WebP assets |
| `scripts/deploy-ota.sh` | `[ACTIVE]` | Atomic live Wi-Fi ADB OTA deploy via `/data/local/tmp`, hardened `loader.sh` v3 (SmartTube OkHttp seed, LeanKey default IME, storage grants), remounts `/system` `ro` |
| `scripts/fetch-smarttube.sh` | `[ACTIVE]` | Downloads latest official SmartTube Stable `armeabi-v7a` APK into `assets/out/SmartTube.apk` for ROM bundling |
| `scripts/push-aex-visuals.sh` | `[ACTIVE]` | Live Wi-Fi ADB push for splash logo, bootanimation & wallpaper |
| `scripts/update-stb-cacerts.sh` | `[ACTIVE]` | Converts host Mozilla 2026 Root CAs to Android `<md5>.0` format & installs to STB |
| `scripts/setup-usb.sh` | `[ACTIVE]` | Installs Linux udev rule for Amlogic `1b8e:c003` USB burning device |
| `scripts/make-bootcard.sh` | `[ACTIVE]` | Creates emergency MicroSD recovery bootcard |
| `backup/` | `[FROZEN]` | Untouched factory dumps (`bootloader_orig.img`, `bootloader_orig_trimmed.bin`, `boot_orig.img`, `sd_recovery_twrp.img`) |
