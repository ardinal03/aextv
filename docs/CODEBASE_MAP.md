# Codebase Map

## Apps (`apps/`)
| Path | Status | Responsibility |
|---|---|---|
| `apps/aex-launcher/AndroidManifest.xml` | `[ACTIVE]` | Default `HOME` / `LEANBACK_HOME` manifest (`com.aex.tv.launcher`, v2.2) |
| `apps/aex-launcher/src/.../LauncherActivity.java` | `[ACTIVE]` | tvOS 2026 5-column launcher, bilingual date/menus, power confirm dialogs, lang sync |
| `apps/aex-launcher/src/.../TvCardView.java` | `[ACTIVE]` | 16:10 full-bleed vivid tile (TV banner or extracted gradient + specular sheen) |
| `apps/aex-launcher/src/.../AdaptiveBackdropView.java` | `[ACTIVE]` | 420ms crossfading atmospheric backdrop with detached animator cleanup |
| `apps/aex-launcher/src/.../ColorExtractor.java` | `[ACTIVE]` | Pure-Java vibrant hue extractor for app icons |
| `apps/aex-launcher/src/.../AppRepository.java` | `[ACTIVE]` | App discovery (`LEANBACK` + `LAUNCHER`), pin/hide persistence, launch AEX Settings |
| `apps/aex-launcher/src/.../AexTheme.java` | `[ACTIVE]` | Color tokens, dp scaler, badge/button drawables |
| `apps/aex-launcher/src/.../AexIcons.java` | `[ACTIVE]` | Zero-asset Canvas vector icons (Wi-Fi, Settings, Memory, Power) |
| `apps/aex-launcher/src/.../AexLang.java` | `[ACTIVE]` | Shared EN/ID helper reading `persist.sys.aex_lang` |
| `apps/aex-launcher/src/.../SystemStats.java` | `[ACTIVE]` | Bilingual network/IP/RAM/storage helpers + clean async `su` runner |
| `apps/aex-settings/AndroidManifest.xml` | `[ACTIVE]` | System Settings app (`com.aex.tv.settings`, v2.2, `ACTION_SETTINGS`, `largeHeap=false`) |
| `apps/aex-settings/src/.../SettingsActivity.java` | `[ACTIVE]` | Deterministic D-pad engine (`dispatchKeyEvent` + Focus Parking + `runFocusSafeSlotUpdate`) |
| `apps/aex-settings/src/.../SettingsTheme.java` | `[ACTIVE]` | tvOS floating minimalist rows, cached focus drawables, visual toggle switches, vector icons |
| `apps/aex-settings/src/.../AexDialog.java` | `[ACTIVE]` | Custom AEX Midnight TV modals (picker, confirm, 10s countdown) with clamped D-pad focus |
| `apps/aex-settings/src/.../NetworkIcons.java` | `[ACTIVE]` | Crisp vector Canvas icons: 4-level Wi-Fi signal arcs, padlock, Ethernet LAN & glowing dot |
| `apps/aex-settings/src/.../NetworkModals.java` | `[ACTIVE]` | Inline-validated Wi-Fi password modal, Add Hidden Network modal, Connection Details modal |
| `apps/aex-settings/src/.../OverscanOverlay.java` | `[ACTIVE]` | Full-screen live interactive HDMI overscan adjuster (cyan corner guides, 90%–100% remote arrows) |
| `apps/aex-settings/src/.../NetworkSection.java` | `[ACTIVE]` | Live BroadcastReceiver Wi-Fi/Ethernet engine, Hero Cards, Saved networks, vector signal & in-place slot |
| `apps/aex-settings/src/.../DisplaySection.java` | `[ACTIVE]` | Full Amlogic HDMI switch (`display/mode` + `freescale_mode` + `window_axis`) + 10s revert & live overscan |
| `apps/aex-settings/src/.../AppsSection.java` | `[ACTIVE]` | Async package loader with real app icons, exit-code checked actions & destructive confirms |
| `apps/aex-settings/src/.../SystemSection.java` | `[ACTIVE]` | Instant live Timezone (`service call alarm 3`), persistent ADB Wi-Fi switch, EN/ID, Root & Power modals |
| `apps/aex-settings/src/.../AboutSection.java` | `[ACTIVE]` | Honest 3-segment `/proc/meminfo` RAM bar (Active/Cache/Available), Free Memory button, storage & OS info |
| `apps/aex-settings/src/.../AexStrings.java` | `[ACTIVE]` | Bilingual EN (primary) / ID persistence & broadcast (`com.aex.tv.ACTION_LANGUAGE_CHANGED`) |
| `apps/aex-settings/src/.../RootShell.java` | `[ACTIVE]` | Hardened `su -c` executor + strict pkg/mode/tz/axis validators & UI lifecycle guard |

## Native Subsystem (`native/`)
| Path | Status | Responsibility |
|---|---|---|
| `native/aex-su/aexsu.c` | `[ACTIVE]` | Hardened C root daemon (`aexsud`) & client (`su`/`aexsu`), `SO_PEERCRED`, `SCM_RIGHTS`, PID reload, `SIGCHLD` fix |

## Device Profiles (`devices/`)
| Path | Status | Responsibility |
|---|---|---|
| `devices/b860h-v1/base/` | `[ACTIVE]` | Stock base images (`system.img`, `boot.img`, `logo.img`, `recovery.img`, `conf.img`, `dtb.img`, `build.prop.base`, `init.post_boot.sh`, `busybox`) |
| `devices/b860h-v1/build-rom.sh` | `[ACTIVE]` | Offline ext4 ROM builder (+56 MB `/system` headroom, zero bloat, AEX core + 2026 CAs) |
| `devices/b860h-v1/flash-rom.sh` | `[ACTIVE]` | USB 2 burning-mode flasher preserving `irremote_update` |

## Assets, Scripts & Tools
| Path | Status | Responsibility |
|---|---|---|
| `assets/generate-branding.py` | `[ACTIVE]` | Generates ZTE-compatible 4:4:4 `logo_aex.img`, 24fps infinite-spinner `bootanimation.zip`, solid wallpaper |
| `scripts/build-aex-su.sh` | `[ACTIVE]` | Compiles statically-linked ARMv7a API 23 `assets/out/aexsu` via NDK 28 |
| `scripts/build-apps.sh` | `[ACTIVE]` | Compiles & v1+v2 signs `AEXLauncher.apk` and `AEXSettings.apk` (Android SDK 35/36, minSdk 23) |
| `scripts/deploy-ota.sh` | `[ACTIVE]` | Atomic live Wi-Fi ADB OTA deploy (`*.new` -> `mv`), exit-code verified, remounts `/system` `ro` |
| `scripts/push-aex-visuals.sh` | `[ACTIVE]` | Live Wi-Fi ADB push for splash logo, bootanimation & wallpaper |
| `scripts/update-stb-cacerts.sh` | `[ACTIVE]` | Converts host Mozilla 2026 Root CAs to Android `<md5>.0` format & installs to STB |
| `scripts/setup-usb.sh` | `[ACTIVE]` | Installs Linux udev rule for Amlogic `1b8e:c003` USB burning device |
| `scripts/make-bootcard.sh` | `[ACTIVE]` | Creates emergency MicroSD recovery bootcard |
| `backup/` | `[FROZEN]` | Untouched factory dumps (`bootloader_orig.img`, `bootloader_orig_trimmed.bin`, `boot_orig.img`, `sd_recovery_twrp.img`) |
