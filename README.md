# AEX TV OS

Ultra-clean, fast, ad-free custom Android TV operating system designed to revive legacy set-top boxes (starting with **ZTE ZXV10 B860H v1.1** / Amlogic S905X, 1 GB RAM).

## Highlights
- **AEX Launcher** (`37 KB`): Apple TV / tvOS inspired 16:10 vivid full-bleed tiles with dynamic adaptive color backdrop and official TV banner support.
- **AEX Settings** (`41 KB`): 2-pane modern TV settings (Wi-Fi scanner/connect, Amlogic HDMI resolution & overscan, App manager, live EN/ID language switch, Timezone, ADB Wi-Fi, built-in AEX Root policy, Power controls).
- **AEX Root (`aexsu`)**: Native statically-linked C root daemon (`SO_PEERCRED` + `SCM_RIGHTS`) controlled inside AEX Settings — zero third-party root manager bloat.
- **Modern HTTPS on Android 6**: Ships 112 up-to-date 2026 Mozilla Root CAs (`ISRG Root X1/X2`, `GTS Root R1–R4`, etc.) so modern streaming apps (including **AEXTube**) work out of the box.
- **Fast Boot**: ~13s cold boot to Home, zero carrier middleware/bloatware, clean solid `#070a10` splash & infinite spinner.

## Quick Commands
- Build native root binary: `bash scripts/build-aex-su.sh`
- Build AEX Launcher & AEX Settings: `bash scripts/build-apps.sh`
- Deploy OTA update over Wi-Fi ADB: `bash scripts/deploy-ota.sh 192.168.1.10`
- Build full B860H v1.1 ROM image: `sudo bash devices/b860h-v1/build-rom.sh`
- Flash over USB 2 burning mode: `bash devices/b860h-v1/flash-rom.sh`

See [docs/INDEX.md](docs/INDEX.md) for full architecture, device specs, and codebase map.
