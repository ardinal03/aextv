#!/bin/bash
set -euo pipefail

STB_IP="${1:-192.168.1.10}"
ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="$ROOT_DIR/assets/cacerts"
TAR_FILE="$(mktemp /tmp/cacerts_2026.XXXXXX.tar)"
trap 'rm -f "$TAR_FILE"' EXIT

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

echo "[1/4] Converting 2026 Mozilla Root CAs to Android cacerts format..."
COUNT=0
for crt in /usr/share/ca-certificates/mozilla/*.crt; do
    [ -f "$crt" ] || continue
    HASH="$(openssl x509 -inform PEM -subject_hash_old -in "$crt" -noout 2>/dev/null || true)"
    [ -n "$HASH" ] || continue
    IDX=0
    while [ -f "$OUT_DIR/${HASH}.${IDX}" ]; do
        IDX=$((IDX + 1))
    done
    DEST="$OUT_DIR/${HASH}.${IDX}"
    {
        openssl x509 -inform PEM -in "$crt"
        openssl x509 -inform PEM -text -fingerprint -noout -in "$crt"
    } > "$DEST"
    COUNT=$((COUNT + 1))
done
echo "Generated $COUNT modern Android Root CA files in $OUT_DIR"
ls -l "$OUT_DIR"/6187b673.* "$OUT_DIR"/985c1f52.* 2>/dev/null || true

echo "[2/4] Packing tar archive..."
tar -cf "$TAR_FILE" -C "$OUT_DIR" .

echo "[3/4] Pushing & installing 2026 Root CAs into STB /system/etc/security/cacerts/ ..."
adb connect "${STB_IP}:5555"
adb -s "${STB_IP}:5555" push "$TAR_FILE" /data/local/tmp/cacerts_2026.tar
adb -s "${STB_IP}:5555" shell "su -c '
set -e
mount -o remount,rw /system
if [ -x /system/xbin/busybox ]; then
    /system/xbin/busybox tar -xf /data/local/tmp/cacerts_2026.tar -C /system/etc/security/cacerts/
else
    tar -xf /data/local/tmp/cacerts_2026.tar -C /system/etc/security/cacerts/
fi
chown -R 0:0 /system/etc/security/cacerts/
chmod 644 /system/etc/security/cacerts/*
rm -f /data/local/tmp/cacerts_2026.tar
sync
mount -o remount,ro /system
'"

echo "[4/4] Verifying ISRG Root X1 & GTS Root R1 on STB and restarting AEXTube..."
adb -s "${STB_IP}:5555" shell "ls -l /system/etc/security/cacerts/6187b673.0 /system/etc/security/cacerts/985c1f52.0; ls /system/etc/security/cacerts/ | wc -l; am force-stop com.aextube.tv"
echo "CACERTS_UPDATE_OK!"
