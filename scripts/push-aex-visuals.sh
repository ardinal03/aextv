#!/bin/bash
set -euo pipefail

STB_IP="${1:-192.168.1.10}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
AEX="$(cd "$(dirname "$0")/.." && pwd)/assets/out"

adb connect "${STB_IP}:5555"
adb -s "${STB_IP}:5555" wait-for-device

echo "[1/4] Staging clean AEX TV visuals in /data/local/tmp/ ..."
adb -s "${STB_IP}:5555" push "$AEX/logo_aex.img" /data/local/tmp/logo_aex.img
adb -s "${STB_IP}:5555" push "$AEX/bootanimation.zip" /data/local/tmp/bootanimation.zip
adb -s "${STB_IP}:5555" push "$AEX/default_wallpaper.png" /data/local/tmp/default_wallpaper.png
adb -s "${STB_IP}:5555" push "$AEX/default_wallpaper.jpg" /data/local/tmp/default_wallpaper.jpg

echo "[2/4] Updating splash logo (/dev/block/logo) & /system visuals..."
adb -s "${STB_IP}:5555" shell "su -c '
set -e
dd if=/data/local/tmp/logo_aex.img of=/dev/block/logo bs=1048576
mount -o remount,rw /system
cp /data/local/tmp/bootanimation.zip /system/media/bootanimation.zip
cp /data/local/tmp/default_wallpaper.png /system/etc/default_wallpaper.png
cp /data/local/tmp/default_wallpaper.jpg /system/etc/default_wallpaper.jpg
chmod 644 /system/media/bootanimation.zip /system/etc/default_wallpaper.png /system/etc/default_wallpaper.jpg
rm -f /data/local/tmp/logo_aex.img /data/local/tmp/bootanimation.zip /data/local/tmp/default_wallpaper.png /data/local/tmp/default_wallpaper.jpg
sync
mount -o remount,ro /system
'"

echo "[3/4] Checking /system free space & files..."
adb -s "${STB_IP}:5555" shell "df /system; ls -l /system/media/bootanimation.zip /system/etc/default_wallpaper.*"

echo "[4/4] Done! Rebooting STB to apply..."
adb -s "${STB_IP}:5555" shell "su -c reboot"
