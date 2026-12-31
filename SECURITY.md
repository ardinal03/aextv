# Security Policy — AEX TV OS

## Privilege & Hardware Safety Model
- **Native Root Daemon (`aexsud` v1.1):** Authenticates callers via pre-fork `SO_PEERCRED` against `/data/system/packages.list` and `/proc/<pid>/comm`, enforces `MAX_WORKERS=8`, `O_NOFOLLOW + fstat`, and socket send timeouts (`SO_SNDTIMEO`). Root access is controlled from AEX Settings (`RootShell.kt` validates package names, modes, timezones, and IPv4 arguments strictly before invoking `su`).
- **System Partition Integrity:** OTA updates (`scripts/deploy-ota.sh`) stage files atomically via `/data/local/tmp` and remount `/system` read-only (`ro`) on completion.
- **Bootloader & Recovery Safety:** `devices/b860h-v1/flash-rom.sh` explicitly preserves `irremote_update` in U-Boot environment variables so remote recovery remains intact.
- **Signing Keys & Proprietary Blobs:** Signing keystores (`*.jks`) and device factory backups (`backup/`, `devices/*/base/*.img`) are git-ignored and must never be committed.

## Reporting a Vulnerability
Please do **not** open a public issue for a security vulnerability (such as privilege escalation in `aexsu` or command injection in `RootShell.kt`). Report it privately via GitHub Security Advisories at `https://github.com/ardinal03/aextv/security/advisories/new` or email `ardinal.arif.s@gmail.com` with reproduction steps and affected component/version.
