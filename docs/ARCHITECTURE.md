# AEX TV OS — Architecture

## 1. Layered System Design
```
+-------------------------------------------------------------------+
|  AEX TV UI Layer (minSdk 23, pure Android SDK, zero bloat)        |
|   - AEX Launcher (com.aex.tv.launcher)  [37 KB, v2.2, HOME]       |
|   - AEX Settings (com.aex.tv.settings)  [57 KB, v2.0, SETTINGS]   |
|   - AEXTube      (com.aextube.tv)       [6 MB, IPTV/Streaming]    |
+-------------------------------------------------------------------+
|  OS Services & Runtime Layer (/system)                            |
|   - AEX Root Daemon (/system/xbin/aexsud + su)  [native C static] |
|   - 2026 Mozilla Root CAs (/system/etc/security/cacerts/, 236 CAs)|
|   - Boot Hook: init.zte.post_boot.sh -> /system/bin/loader.sh     |
|   - Branding: /dev/block/logo + /system/media/bootanimation.zip   |
+-------------------------------------------------------------------+
|  Device HAL Layer (devices/<target>/)                             |
|   - Stock vendor kernel/DTB/Wi-Fi/HDMI/codec blobs (100% intact)  |
|   - Carrier middleware & bloatware stripped cleanly               |
+-------------------------------------------------------------------+
```

## 2. Native AEX Root (`aexsu` / `aexsud`)
- Single statically-linked ARMv7a binary built with NDK r28c (`--target=armv7a-linux-androideabi23 -static`, 257 KB), zero Android 6 linker warnings.
- Boot startup: `/system/bin/loader.sh` spawns `/system/xbin/aexsud` as `uid=0` listening on `/dev/aexsu.sock` (`0666`, `SOCK_CLOEXEC`) with PID tracking at `/dev/aexsu.pid` for clean atomic daemon replacement.
- Client (`su` / `aexsu`) transfers `stdin`/`stdout`/`stderr` FDs via `SCM_RIGHTS` (bounds-checked + 5s handshake timeout + `EINTR` safe); daemon authenticates caller UID via kernel `SO_PEERCRED` and verifies AEX core packages via root/system-owned `/data/system/packages.list` (`debuggable=0`).
- Worker resets `SIGCHLD` to `SIG_DFL` and clears supplementary groups (`setgroups`) before spawning `/system/bin/sh`, guaranteeing accurate command exit code propagation.
- Policy file `/data/misc/aexsu/policy` (`0:0`, `0644`):
  - `0` = Disabled (only `uid 0`, `uid 1000`, and AEX OS core apps allowed for OS management).
  - `1` = **ADB & OS Only** (default — adds `uid 2000` ADB shell).
  - `2` = All Apps.
- Display persistence files `/data/misc/aexsu/{display_mode,window_axis}` are restored automatically at boot by `/system/bin/loader.sh`.

## 3. Bilingual EN/ID Synchronization
- Primary strings: **English (`en`)**; initial default on STB: **Bahasa Indonesia (`id`)**.
- Stored in system property `persist.sys.aex_lang` (`en` | `id`).
- Changing language in `AEX Settings -> System` writes `persist.sys.aex_lang` + `persist.sys.locale` and broadcasts `com.aex.tv.ACTION_LANGUAGE_CHANGED`, immediately refreshing `AEX Settings` and `AEX Launcher`.

## 4. Branding & Visual Parity
- Palette: Midnight `#070a10`, Electric Blue `#4f8cff`, Cyan `#38bdf8`, Slate White `#f8fafc`, `8dp` modern corners.
- Splash (`logo_aex.img`): baseline SOF0 (`0xc0`), `4:4:4`, standard Huffman (`optimize=False`) across all 4 ZTE logo container slots.
- Startup (`bootanimation.zip`): identical `#070a10` + `AEX TV` logo + smooth 24fps infinite circular loading spinner (`ZIP_STORED`).
- Launcher: 5-column 16:10 vivid full-bleed cards with 420ms adaptive color backdrop.

## 5. Modern HTTPS Trust Store (Android 6 Fix)
- Stock Android 6.0.1 lacks `ISRG Root X1/X2` (Let's Encrypt) and `GTS Root R1–R4` (Google Trust Services).
- `scripts/update-stb-cacerts.sh` converts all 112 Mozilla 2026 `.crt` roots into Android `<subject_hash_old>.0` format (e.g. `6187b673.0` = `ISRG Root X1` valid to 2035) and merges them into `/system/etc/security/cacerts/` (236 total CAs).
