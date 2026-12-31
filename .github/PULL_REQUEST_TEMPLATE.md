## Summary

- What changed and why?

## Verification

- [ ] `bash -n scripts/*.sh devices/b860h-v1/*.sh` passes
- [ ] `python3 -m py_compile assets/generate-branding.py` passes
- [ ] `bash scripts/build-aex-su.sh` builds clean static ARMv7a binary
- [ ] `bash scripts/build-apps.sh` builds & verifies `AEXLauncher.apk` and `AEXSettings.apk`
- [ ] No proprietary ROM `.img` dumps or `.jks` signing keys committed
- [ ] `docs/CODEBASE_MAP.md` and `docs/PROGRESS.md` updated if needed
