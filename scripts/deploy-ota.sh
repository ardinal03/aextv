#!/bin/bash
set -euo pipefail

STB_IP="${1:-192.168.1.10}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
OUT="$ROOT_DIR/assets/out"
ADB_PUB="$HOME/.android/adbkey.pub"

for f in "$OUT/aexsu" "$OUT/AEXLauncher.apk" "$OUT/AEXSettings.apk"; do
    if [ ! -f "$f" ]; then
        echo "ERROR: Missing $f — run scripts/build-aex-su.sh and scripts/build-apps.sh first."
        exit 1
    fi
done

ADB_KEY_LINE=""
[ -f "$ADB_PUB" ] && ADB_KEY_LINE="$(cat "$ADB_PUB")"

TMP_LOADER="/tmp/aex_loader.sh"
cat > "$TMP_LOADER" <<EOF
#!/system/bin/sh
if [ -e /dev/.loader_ran ]; then
    exit 0
fi
touch /dev/.loader_ran

if [ ! -e /data/misc/adb/adb_keys ] && [ -n "$ADB_KEY_LINE" ]; then
    mkdir -p /data/misc/adb
    echo '$ADB_KEY_LINE' > /data/misc/adb/adb_keys
    chmod 640 /data/misc/adb/adb_keys
fi

mkdir -p /data/misc/aexsu
if [ ! -e /data/misc/aexsu/policy ]; then
    echo 1 > /data/misc/aexsu/policy
    chmod 644 /data/misc/aexsu/policy
fi

if [ -z "\$(getprop persist.sys.aex_lang)" ]; then
    setprop persist.sys.aex_lang id
fi

MARK=/data/local/AEX_SETUP_DONE
if [ ! -e \$MARK ]; then
    settings put secure install_non_market_apps 1
    settings put global window_animation_scale 0.5
    settings put global transition_animation_scale 0.5
    settings put global animator_duration_scale 0.5
    settings put global device_name "AEX TV"
    touch \$MARK
fi

/system/xbin/aexsud
EOF

echo "[1/4] Connecting & pushing AEX OS components to $STB_IP ..."
adb connect "${STB_IP}:5555"
adb -s "${STB_IP}:5555" push "$OUT/aexsu" /sdcard/aexsu
adb -s "${STB_IP}:5555" push "$OUT/AEXLauncher.apk" /sdcard/AEXLauncher.apk
adb -s "${STB_IP}:5555" push "$OUT/AEXSettings.apk" /sdcard/AEXSettings.apk
adb -s "${STB_IP}:5555" push "$TMP_LOADER" /sdcard/loader.sh
rm -f "$TMP_LOADER"

echo "[2/4] Staging & verifying native aexsu daemon BEFORE replacing old su..."
adb -s "${STB_IP}:5555" shell "su -c '
set -e
mount -o remount,rw /system
cp /sdcard/aexsu /system/xbin/aexsu
cp /sdcard/aexsu /system/xbin/aexsud
chown 0:0 /system/xbin/aexsu /system/xbin/aexsud
chmod 755 /system/xbin/aexsu /system/xbin/aexsud
mkdir -p /data/misc/aexsu
[ -e /data/misc/aexsu/policy ] || echo 1 > /data/misc/aexsu/policy
chmod 644 /data/misc/aexsu/policy
/system/xbin/aexsud
sleep 1
'"

CHECK_ID="$(adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c id" | tr -d '\r')"
echo "aexsu verification: $CHECK_ID"
if ! echo "$CHECK_ID" | grep -q "uid=0(root)"; then
    echo "ABORT: aexsu did not return uid=0(root)! Leaving old su intact."
    exit 1
fi

echo "[3/4] Installing AEX Settings & Launcher, swapping su, removing SuperSU & klampok..."
adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c '
set -e
mount -o remount,rw /system
cp /sdcard/aexsu /system/xbin/su
chown 0:0 /system/xbin/su
chmod 755 /system/xbin/su

cp /sdcard/loader.sh /system/bin/loader.sh
chown 0:0 /system/bin/loader.sh
chmod 755 /system/bin/loader.sh

cp /sdcard/AEXLauncher.apk /system/priv-app/AEXLauncher.apk
cp /sdcard/AEXSettings.apk /system/priv-app/AEXSettings.apk
chown 0:0 /system/priv-app/AEXLauncher.apk /system/priv-app/AEXSettings.apk
chmod 644 /system/priv-app/AEXLauncher.apk /system/priv-app/AEXSettings.apk

rm -f /system/app/klampok.apk \
      /system/priv-app/SuperSU.apk \
      /system/xbin/daemonsu \
      /system/xbin/sugote \
      /system/xbin/sugote-mksh \
      /system/xbin/supolicy \
      /system/lib/libsupol.so \
      /system/supersu.cfg \
      /system/etc/.installed_su_daemon \
      /sdcard/aexsu /sdcard/AEXLauncher.apk /sdcard/AEXSettings.apk /sdcard/loader.sh
rm -rf /data/data/id.klampok.pengaturanstb /data/data/eu.chainfire.supersu

setprop persist.sys.aex_lang id
sync
'"

echo "[4/4] Rebooting STB into pure AEX TV OS..."
adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c reboot"
echo "AEX_OTA_DEPLOY_OK!"
