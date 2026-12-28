# Architectural & Product Decisions

| ID | Decision | Rationale |
|---|---|---|
| ADR-001 | **Pure Android SDK Java apps (`aapt2` + `javac` + `d8`) for Launcher & Settings** | Zero AndroidX/Compose overhead: `AEXLauncher.apk` is `37 KB` and `AEXSettings.apk` is `41 KB`, instant cold start and minimal RAM on 1 GB legacy STBs. |
| ADR-002 | **Custom native C `aexsu` / `aexsud` over Unix socket (`SO_PEERCRED` + `SCM_RIGHTS`)** | Eliminates closed-source SuperSU binaries & icon bloat; policy (`0/1/2`) controlled directly inside AEX Settings. Statically linked with NDK r28c for zero Android 6 linker warnings. **Fallback**: If Zygisk/modules are ever needed in the future, migrate to Magisk patching `devices/b860h-v1/base/boot.img`. |
| ADR-003 | **Keep stock ZTE `Settings.apk` hidden as emergency fallback** | `AEX Settings` handles 99% of daily TV usage; keeping the stock activity reachable under *System -> Legacy Hardware Settings* preserves emergency factory/LAN recovery without cluttering Home. |
| ADR-004 | **2026 Mozilla Root CA merge into `/system/etc/security/cacerts/`** | Fixes `SSLHandshakeException` on Android 6.0.1 for Let's Encrypt (`ISRG Root X1/X2`) and Google Trust Services (`GTS`), enabling AEXTube & modern HTTPS streams system-wide without weakening TLS verification. |
| ADR-005 | **Bilingual EN (primary) / ID (default) via `persist.sys.aex_lang`** | Matches AEX Ecosystem clean bilingual standard; live broadcast updates both AEX Settings and AEX Launcher immediately without reboot. |
| ADR-006 | **Modular `devices/<target>/` workspace layout** | Separates shared AEX apps, native daemon, and branding from device-specific stock blobs/flashing scripts so future legacy STBs (B860H v2, HG680P, etc.) plug in cleanly. |
| ADR-007 | **Dual Wi-Fi scan (`WifiManager` + `dumpsys wifi` fallback) & 10s HDMI auto-revert** | Stock B860H omits `wpa_cli` and Android 6 hides `getScanResults()` when Location Services are off; parsing `dumpsys wifi` guarantees nearby Wi-Fi networks always appear without extra binaries, while 10s HDMI auto-revert prevents blank-screen lockouts. |
