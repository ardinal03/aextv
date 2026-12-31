#!/bin/bash
set -euo pipefail

if [ "$EUID" -ne 0 ]; then
    echo "Run with sudo: sudo bash scripts/make-bootcard.sh /dev/sdX [--yes]"
    exit 1
fi

DEV="${1:-/dev/sda}"
CONFIRM="${2:-}"
ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
UBOOT_SD="$ROOT_DIR/backup/bootloader_orig_trimmed.bin"
TWRP_BAK="$ROOT_DIR/backup/sd_recovery_twrp.img"

if [ ! -f "$UBOOT_SD" ]; then
    echo "ABORT: Required U-Boot image missing: $UBOOT_SD"
    exit 1
fi

# Safety check: verify target is a removable <=35GB USB MicroSD, NEVER an internal NVMe/HDD!
TRAN="$(lsblk -dn -o TRAN "$DEV" 2>/dev/null || true)"
SIZE_B="$(lsblk -dn -b -o SIZE "$DEV" 2>/dev/null || echo 0)"
MODEL="$(lsblk -dn -o MODEL "$DEV" 2>/dev/null || echo unknown)"
if [ "$TRAN" != "usb" ] || [ "$SIZE_B" -gt 35000000000 ] || [ "$SIZE_B" -eq 0 ]; then
    echo "ABORT: $DEV does not look like a <=35GB USB MicroSD (TRAN=$TRAN SIZE=$SIZE_B MODEL=$MODEL)!"
    exit 1
fi

if [ "$CONFIRM" != "--yes" ]; then
    echo "WARNING: This will COMPLETELY WIPE $DEV ($MODEL, $SIZE_B bytes, TRAN=$TRAN)!"
    read -r -p "Type YES to proceed: " ANSWER
    if [ "$ANSWER" != "YES" ]; then
        echo "Aborted."
        exit 1
    fi
fi

MNT="$(mktemp -d /tmp/bootcard_mnt.XXXXXX)"
cleanup() {
    if mountpoint -q "$MNT" 2>/dev/null; then
        umount "$MNT" || true
    fi
    rmdir "$MNT" 2>/dev/null || true
}
trap cleanup EXIT

echo "[1/5] Unmounting $DEV partitions..."
umount "${DEV}"* 2>/dev/null || true

echo "[2/5] Creating MBR + FAT32 partition starting at 4MiB (sector 8192)..."
parted -s "$DEV" mklabel msdos
parted -s "$DEV" mkpart primary fat32 4MiB 100%
partprobe "$DEV" || true
sleep 1

echo "[3/5] Formatting ${DEV}1 as FAT32..."
mkfs.vfat -F 32 -n BOOTCARD "${DEV}1"

echo "[4/5] Writing Amlogic S905X bootloader (BL2@0x200) to $DEV..."
dd if="$UBOOT_SD" of="$DEV" bs=512 seek=1 conv=notrunc,fsync status=progress

echo "[5/5] Copying backed-up TWRP recovery.img back onto BOOTCARD..."
mount "${DEV}1" "$MNT"
if [ -f "$TWRP_BAK" ]; then
    cp -f "$TWRP_BAK" "$MNT/recovery.img"
fi
sync
umount "$MNT"

echo "BOOTCARD_OK: MicroSD $DEV ready!"
