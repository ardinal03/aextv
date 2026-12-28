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
chown 0:0 /data/misc/aexsu
chmod 755 /data/misc/aexsu
if [ ! -e /data/misc/aexsu/policy ]; then
    echo 1 > /data/misc/aexsu/policy
    chown 0:0 /data/misc/aexsu/policy
    chmod 644 /data/misc/aexsu/policy
fi

if [ -z "\$(getprop persist.sys.aex_lang)" ]; then
    setprop persist.sys.aex_lang id
fi

# Safe kernel VM & zRAM tuning for 1 GB RAM STBs
echo 80 > /proc/sys/vm/swappiness 2>/dev/null || true
echo 0 > /proc/sys/vm/page-cluster 2>/dev/null || true
echo 100 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null || true

# Restore persisted ADB Wi-Fi state if configured
if [ -f /data/misc/aexsu/adb_wifi ]; then
    ADB_FLAG="\$(cat /data/misc/aexsu/adb_wifi 2>/dev/null)"
    if [ "\$ADB_FLAG" = "0" ]; then
        setprop service.adb.tcp.port -1
    elif [ "\$ADB_FLAG" = "1" ]; then
        setprop service.adb.tcp.port 5555
    fi
fi

# Restore saved HDMI display mode & overscan axis if present
if [ -f /data/misc/aexsu/display_mode ]; then
    DMODE="\$(cat /data/misc/aexsu/display_mode 2>/dev/null)"
    [ -n "\$DMODE" ] && echo "\$DMODE" > /sys/class/display/mode 2>/dev/null
fi
if [ -f /data/misc/aexsu/window_axis ]; then
    WAXIS="\$(cat /data/misc/aexsu/window_axis 2>/dev/null)"
    if [ -n "\$WAXIS" ]; then
        echo 1 > /sys/class/graphics/fb0/freescale_mode 2>/dev/null
        echo "0 0 1919 1079" > /sys/class/graphics/fb0/free_scale_axis 2>/dev/null
        echo "\$WAXIS" > /sys/class/graphics/fb0/window_axis 2>/dev/null
        echo 0x10001 > /sys/class/graphics/fb0/free_scale 2>/dev/null
    fi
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

# One-shot post-boot RAM trim & permissions (waits until PackageManager is ready)
RAM_MARK=/data/local/AEX_RAM_TUNED_V1
if [ ! -e \$RAM_MARK ]; then
    (
        i=0
        while [ "\$(getprop sys.boot_completed)" != "1" ] && [ \$i -lt 30 ]; do
            sleep 1
            i=\$((i + 1))
        done
        pm grant com.aex.tv.settings android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true
        pm grant com.aex.tv.settings android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.BootBroadcastReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.DreamSetReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.APPInstallSuccessReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.WifiConnectBroadcastReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.MediaEjectReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.ExternalAvailReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.SettingsService 2>/dev/null || true
        pm disable com.droidlogic.SubTitleService 2>/dev/null || true
        pm hide com.droidlogic.SubTitleService 2>/dev/null || true
        touch \$RAM_MARK
    ) &
fi
EOF

echo "[1/4] Connecting & pushing AEX OS components to $STB_IP ..."
adb connect "${STB_IP}:5555"
adb -s "${STB_IP}:5555" wait-for-device
adb -s "${STB_IP}:5555" push "$OUT/aexsu" /sdcard/aexsu
adb -s "${STB_IP}:5555" push "$OUT/AEXLauncher.apk" /sdcard/AEXLauncher.apk
adb -s "${STB_IP}:5555" push "$OUT/AEXSettings.apk" /sdcard/AEXSettings.apk
adb -s "${STB_IP}:5555" push "$TMP_LOADER" /sdcard/loader.sh
rm -f "$TMP_LOADER"

echo "[2/4] Atomically staging & verifying native aexsu daemon BEFORE replacing su..."
adb -s "${STB_IP}:5555" shell "su -c '
set -e
mount -o remount,rw /system
cp /sdcard/aexsu /system/xbin/aexsu.new
cp /sdcard/aexsu /system/xbin/aexsud.new
chown 0:0 /system/xbin/aexsu.new /system/xbin/aexsud.new
chmod 755 /system/xbin/aexsu.new /system/xbin/aexsud.new
mv /system/xbin/aexsu.new /system/xbin/aexsu
mv /system/xbin/aexsud.new /system/xbin/aexsud
mkdir -p /data/misc/aexsu
chown 0:0 /data/misc/aexsu
chmod 755 /data/misc/aexsu
[ -e /data/misc/aexsu/policy ] || echo 1 > /data/misc/aexsu/policy
chown 0:0 /data/misc/aexsu/policy
chmod 644 /data/misc/aexsu/policy
/system/xbin/aexsud
sleep 1
'"

CHECK_ID="$(adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c id" | tr -d '\r')"
echo "aexsu identity check: $CHECK_ID"
if ! echo "$CHECK_ID" | grep -q "uid=0(root)"; then
    echo "ABORT: aexsu did not return uid=0(root)! Leaving old su intact."
    exit 1
fi
CHECK_RC="$(adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c true; echo RC=\$?" | tr -d '\r')"
echo "aexsu exit-code check: $CHECK_RC"
if ! echo "$CHECK_RC" | grep -q "RC=0"; then
    echo "ABORT: aexsu exit code propagation failed ($CHECK_RC)!"
    exit 1
fi

echo "[3/4] Atomically installing AEX Settings & Launcher, swapping su, and remounting /system ro..."
adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c '
set -e
mount -o remount,rw /system

cp /sdcard/aexsu /system/xbin/su.new
chown 0:0 /system/xbin/su.new
chmod 755 /system/xbin/su.new
mv /system/xbin/su.new /system/xbin/su

cp /sdcard/loader.sh /system/bin/loader.sh.new
chown 0:0 /system/bin/loader.sh.new
chmod 755 /system/bin/loader.sh.new
mv /system/bin/loader.sh.new /system/bin/loader.sh

cp /sdcard/AEXLauncher.apk /system/priv-app/AEXLauncher.apk.new
cp /sdcard/AEXSettings.apk /system/priv-app/AEXSettings.apk.new
chown 0:0 /system/priv-app/AEXLauncher.apk.new /system/priv-app/AEXSettings.apk.new
chmod 644 /system/priv-app/AEXLauncher.apk.new /system/priv-app/AEXSettings.apk.new
mv /system/priv-app/AEXLauncher.apk.new /system/priv-app/AEXLauncher.apk
mv /system/priv-app/AEXSettings.apk.new /system/priv-app/AEXSettings.apk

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

if [ -z \"\$(getprop persist.sys.aex_lang)\" ]; then
    setprop persist.sys.aex_lang id
fi

# Apply safe background RAM trim immediately (keeps ZTE MainActivity fallback intact)
pm disable com.zte.iptvclient.android.settings/.common.BootBroadcastReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.DreamSetReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.APPInstallSuccessReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.WifiConnectBroadcastReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.MediaEjectReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.ExternalAvailReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.SettingsService 2>/dev/null || true
pm disable com.droidlogic.SubTitleService 2>/dev/null || true
pm hide com.droidlogic.SubTitleService 2>/dev/null || true
pm grant com.aex.tv.settings android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true
pm grant com.aex.tv.settings android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
touch /data/local/AEX_RAM_TUNED_V1

sync
mount -o remount,ro /system 2>/dev/null || true
'"

echo "[4/4] Rebooting STB into hardened AEX TV OS..."
adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c reboot"
echo "AEX_OTA_DEPLOY_OK!"
