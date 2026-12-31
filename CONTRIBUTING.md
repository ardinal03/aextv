# Contributing to AEX TV OS

Thanks for helping keep legacy 1 GB RAM set-top boxes out of e-waste!

## Before Opening a PR
1. Read [AGENTS.md](AGENTS.md) and [docs/INDEX.md](docs/INDEX.md) to understand hardware safety rules and D-Pad UX invariants.
2. Never commit proprietary stock ROM dumps (`*.img`, `backup/`), signing keystores (`*.jks`), or prebuilt third-party APKs.
3. Keep `AEX Launcher` and `AEX Settings` dependency-free (no AndroidX/Compose bloat) so both stay lean and fast on Android 6 / 1 GB RAM STBs.
4. Keep English and Bahasa Indonesia (`AexLang.kt`, `AexStrings.kt`) in sync for every UI string.

## Local Verification Checklist
```bash
# Validate shell scripts and branding generator
bash -n scripts/*.sh devices/b860h-v1/*.sh
python3 -m py_compile assets/generate-branding.py

# Compile native C aexsu (requires Android NDK)
bash scripts/build-aex-su.sh

# Compile & R8-shrink AEX Launcher and AEX Settings (requires Android SDK + kotlinc + JDK 21)
bash scripts/build-apps.sh
```

Update `docs/CODEBASE_MAP.md` and `docs/PROGRESS.md` whenever you add or change modules, system hooks, or device profiles.
