#!/bin/bash
set -euo pipefail

DEV_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$DEV_DIR/../.." && pwd)"
UPD="$ROOT_DIR/tools/aml-flash-tool/tools/linux-x86/update"
BASE="$DEV_DIR/base"
ASSETS="$ROOT_DIR/assets/out"
ROM_SYS="$ROOT_DIR/out/b860h-v1/system.img"

for f in "$UPD" "$BASE/dtb.img" "$ASSETS/logo_aex.img" "$ROM_SYS"; do
    if [ ! -f "$f" ]; then
        echo "ERROR: Missing $f"
        exit 1
    fi
done

echo "[1/5] Identifying STB on USB 2 burning port..."
OUT="$("$UPD" identify 2>&1 || true)"
echo "$OUT"
if ! echo "$OUT" | grep -q "0-7-0-16"; then
    echo "ERROR: STB must be in U-Boot USB burning mode (0-7-0-16) on USB 2 port."
    exit 1
fi

echo "[2/5] Initializing DTB & eMMC partition table..."
"$UPD" bulkcmd "echo 12345" || true
"$UPD" mwrite "$BASE/dtb.img" mem dtb normal
"$UPD" bulkcmd "disk_initial 0"

echo "[3/5] Flashing AEX TV splash logo..."
"$UPD" partition logo "$ASSETS/logo_aex.img"

echo "[4/5] Flashing AEX TV OS system.img..."
"$UPD" partition system "$ROM_SYS"

echo "[5/5] Formatting data/cache, setting U-Boot env (preserving USB burn hook), and rebooting..."
"$UPD" bulkcmd "amlmmc erase data"
"$UPD" bulkcmd "amlmmc erase cache"
"$UPD" bulkcmd "setenv hdmimode 720p60hz"
"$UPD" bulkcmd "setenv outputmode 720p60hz"
"$UPD" bulkcmd "setenv -f EnableSelinux permissive"
"$UPD" bulkcmd "setenv firstboot 1"
"$UPD" bulkcmd "setenv irremote_update update 1000"
"$UPD" bulkcmd "saveenv"
"$UPD" bulkcmd "reset" || true

echo "AEX_ROM_FLASH_OK!"
