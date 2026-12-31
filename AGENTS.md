# AEX TV OS — Workspace Rules & Context Protocol

## 1. Token-Saving Analysis Protocol (MANDATORY)
- **NEVER read full source files blindly** when analyzing features, architecture, or bugs.
- **Always start with `docs/INDEX.md`**, then open ONLY the specific doc needed (`docs/CODEBASE_MAP.md`, `docs/ARCHITECTURE.md`, `docs/DEVICE_B860H_V1.md`, `docs/PROGRESS.md`, `docs/DECISIONS.md`).
- Only read targeted line ranges (`StartLine`/`EndLine`) in source files when editing or debugging an exact implementation detail.

## 2. Mandatory Post-Task Documentation Sync
After completing ANY task (OS feature, app update, native daemon change, device config, or bugfix), update:
1. `docs/CODEBASE_MAP.md` — file paths, status, symbols/responsibilities.
2. `docs/PROGRESS.md` — mark completed items and append a concise changelog row.
3. `docs/ARCHITECTURE.md` / `docs/DEVICE_B860H_V1.md` — if system contracts, sysfs hooks, or partition flows changed.
4. `docs/DECISIONS.md` — record any new architectural decision.
- Keep all docs compact, structured, and tabular (high signal, low prose).

## 3. Product & Engineering Guardrails
- **Identity**: **AEX TV OS** — ultra-clean, fast, ad-free custom Android TV OS built to revive legacy set-top boxes (hero target: ZTE ZXV10 B860H v1.1, modular for additional Amlogic/legacy STBs).
- **Aesthetic**: Follow `docs/UI_DESIGN_SPEC.md` (**Dark Precision**): calm matte obsidian (`#090C12`), **zero unnecessary borders**, sharp architectural geometry (`2–4dp` radii, never bubbly rounded boxes), **zero pill badges for info/status**, slim pill toggle switches with larger thumb, unified frosted-glass focus + `3dp` `#4F8CFF` left accent bar, borderless solid-primary/smoked-glass buttons, constrained `~780dp` TV content width, and minimal `›` chevrons.
- **Language**: Strict bilingual **English** (primary) & **Bahasa Indonesia** (default on STB), live-synced across `AEX Settings` and `AEX Launcher` via `persist.sys.aex_lang`. All other languages prohibited.
- **Core Stack**: Zero closed-source third-party root/settings bloat. Uses native **AEX Root (`aexsu`/`aexsud`)**, **AEX Launcher**, **AEX Settings**, **AEXTube**, and an up-to-date **2026 Mozilla Root CA bundle**.
- **Hardware Safety**: Never wipe `irremote_update` from U-Boot env (`setenv irremote_update update 1000`), never overwrite verified bootloader unless performing explicit recovery, and never suggest opening hardware casing / short-pinning.
- **SRP**: Keep Java/C modules small, single-responsibility, and zero-dependency so apps stay `< 50 KB` and boot stays `< 15s` on 1 GB RAM STBs.
