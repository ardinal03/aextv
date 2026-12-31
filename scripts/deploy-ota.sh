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

TMP_LOADER="$(mktemp /tmp/aex_loader.XXXXXX.sh)"
trap 'rm -f "$TMP_LOADER"' EXIT

cat > "$TMP_LOADER" <<'EOF'
#!/system/bin/sh
if [ -e /dev/.loader_ran ]; then
    exit 0
fi
touch /dev/.loader_ran

if [ ! -e /data/misc/adb/adb_keys ] && [ -f /system/etc/aex_adbkey.pub ]; then
    mkdir -p /data/misc/adb
    cp /system/etc/aex_adbkey.pub /data/misc/adb/adb_keys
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

if [ -z "$(getprop persist.sys.aex_lang)" ]; then
    setprop persist.sys.aex_lang id
fi

# Start native AEX Root daemon early before deferred post-boot tasks
/system/xbin/aexsud

# Safe kernel VM & zRAM tuning for 1 GB RAM STBs
echo 80 > /proc/sys/vm/swappiness 2>/dev/null || true
echo 0 > /proc/sys/vm/page-cluster 2>/dev/null || true
echo 100 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null || true

# Stop unused vendor PPPoE wrapper on home Wi-Fi/DHCP LAN
stop pppoe_wrapper 2>/dev/null || true

# Restore persisted ADB Wi-Fi state & restart adbd so change takes effect
if [ -f /data/misc/aexsu/adb_wifi ]; then
    ADB_FLAG="$(cat /data/misc/aexsu/adb_wifi 2>/dev/null)"
    if [ "$ADB_FLAG" = "0" ]; then
        setprop service.adb.tcp.port -1
        stop adbd 2>/dev/null || true
        start adbd 2>/dev/null || true
    elif [ "$ADB_FLAG" = "1" ]; then
        setprop service.adb.tcp.port 5555
        stop adbd 2>/dev/null || true
        start adbd 2>/dev/null || true
    fi
fi

# Restore saved HDMI display mode & overscan axis if present
if [ -f /data/misc/aexsu/display_mode ]; then
    DMODE="$(cat /data/misc/aexsu/display_mode 2>/dev/null)"
    [ -n "$DMODE" ] && echo "$DMODE" > /sys/class/display/mode 2>/dev/null
fi
if [ -f /data/misc/aexsu/window_axis ]; then
    WAXIS="$(cat /data/misc/aexsu/window_axis 2>/dev/null)"
    if [ -n "$WAXIS" ]; then
        echo 1 > /sys/class/graphics/fb0/freescale_mode 2>/dev/null
        echo "0 0 1919 1079" > /sys/class/graphics/fb0/free_scale_axis 2>/dev/null
        echo "$WAXIS" > /sys/class/graphics/fb0/window_axis 2>/dev/null
        echo 0x10001 > /sys/class/graphics/fb0/free_scale 2>/dev/null
    fi
fi

# Deferred post-boot setup, RAM trim & DNS persistence (waits up to 120s for PackageManager)
(
    i=0
    while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 120 ]; do
        sleep 1
        i=$((i + 1))
    done
    if [ "$(getprop sys.boot_completed)" != "1" ]; then
        exit 0
    fi

    MARK=/data/local/AEX_SETUP_DONE
    if [ ! -e "$MARK" ]; then
        settings put secure install_non_market_apps 1 2>/dev/null || true
        settings put global window_animation_scale 0.5 2>/dev/null || true
        settings put global transition_animation_scale 0.5 2>/dev/null || true
        settings put global animator_duration_scale 0.5 2>/dev/null || true
        settings put global device_name "AEX TV" 2>/dev/null || true
        IME_LK="org.liskovsoft.androidtv.rukeyboard/com.liskovsoft.leankeyboard.ime.LeanbackImeService"
        if ime list -s -a 2>/dev/null | grep -q "$IME_LK"; then
            ime enable "$IME_LK" 2>/dev/null || true
            ime set "$IME_LK" 2>/dev/null || true
        fi
        for p in org.courville.nova me.zhanghai.android.files cm.aptoidetv.pt com.phlox.tvwebbrowser; do
            pm grant "$p" android.permission.READ_EXTERNAL_STORAGE 2>/dev/null || true
            pm grant "$p" android.permission.WRITE_EXTERNAL_STORAGE 2>/dev/null || true
        done
        touch "$MARK"
    fi

    RAM_MARK=/data/local/AEX_RAM_TUNED_V2
    if [ ! -e "$RAM_MARK" ]; then
        pm grant com.aex.tv.settings android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true
        pm grant com.aex.tv.settings android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
        pm grant com.aex.tv.launcher android.permission.READ_EXTERNAL_STORAGE 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.BootBroadcastReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.DreamSetReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.APPInstallSuccessReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.WifiConnectBroadcastReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.MediaEjectReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.ExternalAvailReceiver 2>/dev/null || true
        pm disable com.zte.iptvclient.android.settings/.common.SettingsService 2>/dev/null || true
        pm disable com.droidlogic.SubTitleService 2>/dev/null || true
        pm hide com.droidlogic.SubTitleService 2>/dev/null || true
        pm disable com.android.location.fused 2>/dev/null || true
        touch "$RAM_MARK"
    fi

    am force-stop com.zte.iptvclient.android.settings 2>/dev/null || true

    # Ensure SmartTube defaults to OkHttp on Android 6.0.1 (avoids libcronet SIGABRT playback crash)
    ST_PREF=/data/data/org.smarttube.stable/files/app_prefs/video_player_tweaks_data
    if [ ! -f "$ST_PREF" ] && [ -d /data/data/org.smarttube.stable ]; then
        ST_UID=""
        while read P U _; do
            if [ "$P" = "org.smarttube.stable" ]; then
                ST_UID="$U"
                break
            fi
        done < /data/system/packages.list
        if [ -n "$ST_UID" ]; then
            mkdir -p /data/data/org.smarttube.stable/files/app_prefs
            printf '%s' 'false%OB%false%OB%false%OB%false%OB%false%OB%false%OB%null%OB%true%OB%false%OB%false%OB%false%OB%false%OB%false%OB%21495782%OB%null%OB%false%OB%false%OB%false%OB%false%OB%false%OB%true%OB%1.0%OB%false%OB%false%OB%true%OB%true%OB%1%OB%false%OB%false%OB%false%OB%false%OB%false%OB%false%OB%0%OB%false%OB%true%OB%false%OB%100%OB%false%OB%false%OB%true%OB%true%OB%true%OB%null%OB%true%OB%true%OB%true%OB%false%OB%null%OB%false%OB%false%OB%false%OB%false%OB%null%OB%true%OB%false%OB%false%OB%false%OB%false%OB%true%OB%false%OB%null%OB%false%OB%false' > "$ST_PREF"
            chown -R "${ST_UID}:${ST_UID}" /data/data/org.smarttube.stable/files
            chmod 700 /data/data/org.smarttube.stable/files /data/data/org.smarttube.stable/files/app_prefs
            chmod 600 "$ST_PREF"
            restorecon -R /data/data/org.smarttube.stable/files 2>/dev/null || true
        fi
    fi

    # Restore persisted custom DNS if configured
    if [ -f /data/misc/aexsu/dns ]; then
        read D1 D2 < /data/misc/aexsu/dns 2>/dev/null || true
        if [ -n "$D1" ] && [ -n "$D2" ]; then
            setprop net.dns1 "$D1"
            setprop net.dns2 "$D2"
            NETID="$(dumpsys connectivity 2>/dev/null | grep 'CONNECTED/CONNECTED' | head -n 1 | sed -n 's/.*Network\[\([0-9]*\)\].*/\1/p')"
            [ -n "$NETID" ] && ndc resolver setnetdns "$NETID" "" "$D1" "$D2" 2>/dev/null || true
        fi
    fi
) &
EOF

echo "[1/4] Connecting & staging AEX OS components in /data/local/tmp on $STB_IP ..."
adb connect "${STB_IP}:5555"
adb -s "${STB_IP}:5555" wait-for-device
adb -s "${STB_IP}:5555" push "$OUT/aexsu" /data/local/tmp/aexsu
adb -s "${STB_IP}:5555" push "$OUT/AEXLauncher.apk" /data/local/tmp/AEXLauncher.apk
adb -s "${STB_IP}:5555" push "$OUT/AEXSettings.apk" /data/local/tmp/AEXSettings.apk
adb -s "${STB_IP}:5555" push "$TMP_LOADER" /data/local/tmp/loader.sh
if [ -f "$ADB_PUB" ]; then
    adb -s "${STB_IP}:5555" push "$ADB_PUB" /data/local/tmp/aex_adbkey.pub
fi

echo "[2/4] Atomically staging & verifying native aexsu daemon BEFORE replacing su..."
adb -s "${STB_IP}:5555" shell "su -c '
set -e
mount -o remount,rw /system
cp /data/local/tmp/aexsu /system/xbin/aexsu.new
cp /data/local/tmp/aexsu /system/xbin/aexsud.new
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

cp /data/local/tmp/aexsu /system/xbin/su.new
chown 0:0 /system/xbin/su.new
chmod 755 /system/xbin/su.new
mv /system/xbin/su.new /system/xbin/su

cp /data/local/tmp/loader.sh /system/bin/loader.sh.new
chown 0:0 /system/bin/loader.sh.new
chmod 755 /system/bin/loader.sh.new
mv /system/bin/loader.sh.new /system/bin/loader.sh

if [ -f /data/local/tmp/aex_adbkey.pub ]; then
    cp /data/local/tmp/aex_adbkey.pub /system/etc/aex_adbkey.pub.new
    chown 0:0 /system/etc/aex_adbkey.pub.new
    chmod 644 /system/etc/aex_adbkey.pub.new
    mv /system/etc/aex_adbkey.pub.new /system/etc/aex_adbkey.pub
fi

cp /data/local/tmp/AEXLauncher.apk /system/priv-app/AEXLauncher.apk.new
cp /data/local/tmp/AEXSettings.apk /system/priv-app/AEXSettings.apk.new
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
      /data/local/tmp/aexsu /data/local/tmp/AEXLauncher.apk /data/local/tmp/AEXSettings.apk /data/local/tmp/loader.sh /data/local/tmp/aex_adbkey.pub
rm -rf /data/data/id.klampok.pengaturanstb /data/data/eu.chainfire.supersu

if [ -z \"\$(getprop persist.sys.aex_lang)\" ]; then
    setprop persist.sys.aex_lang id
fi

# Apply safe background RAM trim immediately (keeps ZTE MainActivity fallback & Bluetooth intact)
pm disable com.zte.iptvclient.android.settings/.common.BootBroadcastReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.DreamSetReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.APPInstallSuccessReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.WifiConnectBroadcastReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.MediaEjectReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.ExternalAvailReceiver 2>/dev/null || true
pm disable com.zte.iptvclient.android.settings/.common.SettingsService 2>/dev/null || true
pm disable com.droidlogic.SubTitleService 2>/dev/null || true
pm hide com.droidlogic.SubTitleService 2>/dev/null || true
pm disable com.android.location.fused 2>/dev/null || true
pm grant com.aex.tv.settings android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true
pm grant com.aex.tv.settings android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
pm grant com.aex.tv.launcher android.permission.READ_EXTERNAL_STORAGE 2>/dev/null || true
am force-stop com.zte.iptvclient.android.settings 2>/dev/null || true
stop pppoe_wrapper 2>/dev/null || true
touch /data/local/AEX_RAM_TUNED_V2

sync
mount -o remount,ro /system 2>/dev/null || true
'"

echo "[4/4] Rebooting STB into hardened AEX TV OS..."
adb -s "${STB_IP}:5555" shell "/system/xbin/aexsu -c reboot"
echo "AEX_OTA_DEPLOY_OK!"
