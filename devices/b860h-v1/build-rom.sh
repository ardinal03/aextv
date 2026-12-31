#!/bin/bash
set -euo pipefail

if [ "$EUID" -ne 0 ]; then
    echo "Run with sudo: sudo bash devices/b860h-v1/build-rom.sh"
    exit 1
fi

DEV_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$DEV_DIR/../.." && pwd)"
BASE="$DEV_DIR/base"
ASSETS="$ROOT_DIR/assets"
OUT_ASSETS="$ASSETS/out"
OUT_ROM="$ROOT_DIR/out/b860h-v1"
SYSIMG="$OUT_ROM/system.img"
SYSDIR="$OUT_ROM/mnt"
USER_HOME="$(getent passwd "${SUDO_USER:-ardinal03}" | cut -d: -f6)"
ADB_PUB="$USER_HOME/.android/adbkey.pub"
AEXTUBE_APK="/home/ardinal03/Data/Projects/AEX Ecosystem/AEXTube/app/build/outputs/apk/release/app-armeabi-v7a-release.apk"
SMARTTUBE_APK="$OUT_ASSETS/SmartTube.apk"
APPS_DIR="$OUT_ASSETS/apps"

for f in \
    "$BASE/system.img" "$BASE/build.prop.base" "$BASE/init.post_boot.sh" "$BASE/busybox" \
    "$OUT_ASSETS/bootanimation.zip" "$OUT_ASSETS/default_wallpaper.png" "$OUT_ASSETS/default_wallpaper.jpg" \
    "$OUT_ASSETS/AEXLauncher.apk" "$OUT_ASSETS/AEXSettings.apk" "$OUT_ASSETS/aexsu"; do
    if [ ! -f "$f" ]; then
        echo "ERROR: Required build artifact missing: $f"
        exit 1
    fi
done

cleanup() {
    if mountpoint -q "$SYSDIR" 2>/dev/null; then
        umount "$SYSDIR" || true
    fi
}
trap cleanup EXIT

mkdir -p "$OUT_ROM" "$SYSDIR"
echo "[1/6] Copying stock base system.img for B860H v1.1..."
cp -f "$BASE/system.img" "$SYSIMG"
chmod 644 "$SYSIMG"

echo "[2/6] Mounting system.img..."
mount -o loop,noatime,rw,sync "$SYSIMG" "$SYSDIR"

echo "[3/6] Stripping carrier bloatware, mobile-only services, bootvideo, and legacy apps..."
rm -rf "$SYSDIR/preinstall" "$SYSDIR/tts"
rm -f "$SYSDIR/media/bootvideo"
rm -rf "$SYSDIR/media/audio/ringtones/"* "$SYSDIR/media/audio/alarms/"* "$SYSDIR/media/audio/notifications/"*

for d in \
    app/apk app/AppInstaller app/AppsListApi app/AuthConfig app/Browser \
    app/FileBrowser app/HomeMediaCenter app/NetworkTest app/QuickSearchBox \
    app/SubtitleService app/ztehelper app/Camera2 app/Music \
    app/DownloadProviderUi app/BasicDreams app/Galaxy4 \
    app/HoloSpiralWallpaper app/LiveWallpapers app/LiveWallpapersPicker \
    app/NoiseField app/PhaseBeam app/SoundRecorder app/OpenWnn app/Miracast \
    app/UserDictionaryProvider app/WallpaperCropper app/MusicFX \
    app/HTMLViewer app/NativeImagePlayer \
    priv-app/Gallery2 priv-app/Contacts priv-app/LiveTv \
    priv-app/OneTimeInitializer priv-app/TelephonyProvider priv-app/WAPPushManager \
    priv-app/ContactsProvider priv-app/BackupRestoreConfirmation priv-app/SharedStorageBackup
do
    rm -rf "$SYSDIR/$d"
done

for f in \
    app/ajvm.apk app/apm-targetad_ti-zte860_v2.3.0_230-release.apk \
    app/FactoryTestTool.apk app/IPTV.apk app/iptvclient_boot-release.apk \
    app/Licauth.apk app/MSGAPK.apk app/MSGAPKSub.apk \
    app/popup-release-signed.apk app/signed_UseeStore_v0.9.2.apk \
    app/signed-control-release-0.0.0.4.7.apk app/SubtitleService.apk \
    app/launcher_tkz4.apk app/com.google.android.tts-3.10.10-210310101.apk \
    app/MainControl.apk app/sqm.apk app/AppsMgr-release.apk \
    app/AptoideTV-3.3.1-useeapps.apk app/VideoTestTool.apk \
    app/mcspbase.apk app/NaAgent.apk app/netmanager.apk \
    app/nmAssistant.apk app/OSDService.apk app/ZeroCfgUI.apk \
    app/Dlnagwapt.apk app/dlna.apk app/TVClient.apk \
    bin/netaccess bin/depconfig
do
    rm -f "$SYSDIR/$f"
done
rm -f "$SYSDIR"/app/ZTE*.apk

echo "[4/6] Installing AEX TV OS 1.2 core (Launcher, Settings, AEXTube, SmartTube, AEX Root, 2026 CAs)..."
sed -e 's/^ro\.wifi\.channels=.*/ro.wifi.channels=13/' \
    -e 's/^#service\.bootvideo=0/service.bootvideo=0/' \
    -e 's/^ro\.build\.display\.id=.*/ro.build.display.id=AEX TV OS 1.2/' \
    -e 's/^ro\.product\.model=.*/ro.product.model=AEX TV/' \
    -e 's/^ro\.product\.name=.*/ro.product.name=AEX_TV/' \
    -e 's/^net\.bt\.name=.*/net.bt.name=AEX TV/' \
    -e 's|^ro\.config\.wallpaper=.*|ro.config.wallpaper=/system/etc/default_wallpaper.png|' \
    "$BASE/build.prop.base" > "$SYSDIR/build.prop"
cat >> "$SYSDIR/build.prop" <<'EOF'

# AEX TV OS Locale, Timezone, Low-RAM & Fast Boot
persist.sys.aex_lang=id
persist.sys.locale=id-ID
persist.sys.language=id
persist.sys.country=ID
persist.sys.timezone=Asia/Jakarta
ro.config.nocheckin=1
ro.config.low_ram=true
ro.radio.noril=true
dalvik.vm.heapgrowthlimit=96m
dalvik.vm.heapsize=192m
EOF

if ! file "$SYSDIR/build.prop" | grep -qi "ASCII text"; then
    echo "ERROR: build.prop is not clean ASCII!"
    exit 1
fi

# Visual branding assets
cp -f "$OUT_ASSETS/bootanimation.zip" "$SYSDIR/media/bootanimation.zip"
cp -f "$OUT_ASSETS/default_wallpaper.png" "$SYSDIR/etc/default_wallpaper.png"
cp -f "$OUT_ASSETS/default_wallpaper.jpg" "$SYSDIR/etc/default_wallpaper.jpg"

# Clean hosts & 2026 Root CAs
printf "127.0.0.1 localhost\n::1 ip6-localhost\n" > "$SYSDIR/etc/hosts"
if [ -d "$ASSETS/cacerts" ]; then
    cp -f "$ASSETS/cacerts/"* "$SYSDIR/etc/security/cacerts/"
fi

# Native AEX Root (aexsu + aexsud + su) + busybox
cp -f "$BASE/busybox" "$SYSDIR/xbin/busybox"
cp -f "$OUT_ASSETS/aexsu" "$SYSDIR/xbin/aexsu"
cp -f "$OUT_ASSETS/aexsu" "$SYSDIR/xbin/aexsud"
cp -f "$OUT_ASSETS/aexsu" "$SYSDIR/xbin/su"

# AEX OS Core Apps (AEX Launcher + AEX Settings + AEXTube + SmartTube + No-GMS TV Suite)
cp -f "$OUT_ASSETS/AEXLauncher.apk" "$SYSDIR/priv-app/AEXLauncher.apk"
cp -f "$OUT_ASSETS/AEXSettings.apk" "$SYSDIR/priv-app/AEXSettings.apk"
if [ -f "$AEXTUBE_APK" ]; then
    cp -f "$AEXTUBE_APK" "$SYSDIR/app/AEXTube.apk"
fi

install_sys_app() {
    local name="$1"
    local apk="$2"
    local exclude="${3:-}"
    [ -f "$apk" ] || return 0
    mkdir -p "$SYSDIR/app/$name"
    cp -f "$apk" "$SYSDIR/app/$name/$name.apk"
    if unzip -l "$apk" "lib/armeabi-v7a/*.so" >/dev/null 2>&1; then
        mkdir -p "$SYSDIR/app/$name/lib/arm"
        if [ -n "$exclude" ]; then
            unzip -j -o -q "$apk" "lib/armeabi-v7a/*.so" -x "$exclude" -d "$SYSDIR/app/$name/lib/arm/" || true
        else
            unzip -j -o -q "$apk" "lib/armeabi-v7a/*.so" -d "$SYSDIR/app/$name/lib/arm/" || true
        fi
    fi
    chown -R 0:0 "$SYSDIR/app/$name"
    find "$SYSDIR/app/$name" -type d -exec chmod 755 {} +
    find "$SYSDIR/app/$name" -type f -exec chmod 644 {} +
}

# Omit libcronet from SmartTube (crashes with SIGABRT on Android 6.0.1); loader.sh defaults SmartTube to OkHttp
install_sys_app "SmartTube" "$SMARTTUBE_APK" "*libcronet*"
install_sys_app "LeanKeyKeyboard" "$APPS_DIR/LeanKeyKeyboard.apk"
install_sys_app "AptoideTV" "$APPS_DIR/AptoideTV.apk"
install_sys_app "NovaVideoPlayer" "$APPS_DIR/NovaVideoPlayer.apk"
install_sys_app "JellyfinTV" "$APPS_DIR/JellyfinTV.apk"
install_sys_app "MaterialFiles" "$APPS_DIR/MaterialFiles.apk"
install_sys_app "TVBro" "$APPS_DIR/TVBro.apk"

# Boot hooks & middleware neutralization
sed 's/^ifconfig eth0/# ifconfig eth0/' "$BASE/init.post_boot.sh" > "$SYSDIR/bin/init.zte.post_boot.sh"
printf "\n/system/bin/loader.sh &\n" >> "$SYSDIR/bin/init.zte.post_boot.sh"

cat > "$SYSDIR/bin/zte_middleware.sh" <<'EOF'
#!/system/bin/sh
exit 0
EOF

if [ -f "$ADB_PUB" ]; then
    cp -f "$ADB_PUB" "$SYSDIR/etc/aex_adbkey.pub"
    chown 0:0 "$SYSDIR/etc/aex_adbkey.pub"
    chmod 644 "$SYSDIR/etc/aex_adbkey.pub"
fi

cat > "$SYSDIR/bin/loader.sh" <<'EOF'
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

# Ownership & permissions
chown 0:0 "$SYSDIR/build.prop" "$SYSDIR/etc/hosts" \
    "$SYSDIR/media/bootanimation.zip" "$SYSDIR/etc/default_wallpaper.png" "$SYSDIR/etc/default_wallpaper.jpg" \
    "$SYSDIR/priv-app/AEXLauncher.apk" "$SYSDIR/priv-app/AEXSettings.apk" \
    "$SYSDIR/bin/init.zte.post_boot.sh" "$SYSDIR/bin/loader.sh" "$SYSDIR/bin/zte_middleware.sh"
chown -R 0:0 "$SYSDIR/xbin" "$SYSDIR/etc/security/cacerts"

chmod 644 "$SYSDIR/build.prop" "$SYSDIR/etc/hosts" \
    "$SYSDIR/media/bootanimation.zip" "$SYSDIR/etc/default_wallpaper.png" "$SYSDIR/etc/default_wallpaper.jpg" \
    "$SYSDIR/priv-app/AEXLauncher.apk" "$SYSDIR/priv-app/AEXSettings.apk" \
    "$SYSDIR/etc/security/cacerts/"*
[ -f "$SYSDIR/app/AEXTube.apk" ] && chown 0:0 "$SYSDIR/app/AEXTube.apk" && chmod 644 "$SYSDIR/app/AEXTube.apk"
chmod 755 "$SYSDIR/bin/init.zte.post_boot.sh" "$SYSDIR/bin/loader.sh" "$SYSDIR/bin/zte_middleware.sh" "$SYSDIR/xbin/"*

echo "[5/6] Unmounting & verifying ext4 filesystem..."
sync
umount "$SYSDIR"
fsck_ok() {
    local rc=0
    e2fsck -f -y "$1" || rc=$?
    if [ "$rc" -gt 1 ]; then
        echo "ERROR: e2fsck failed with exit code $rc on $1" >&2
        exit "$rc"
    fi
}
fsck_ok "$SYSIMG"

echo "[6/6] Packing system.img with +56MB free headroom..."
resize2fs -M "$SYSIMG"
fsck_ok "$SYSIMG"
CUR_MB=$(( ($(stat -c%s "$SYSIMG") / 1048576) + 56 ))
truncate -s "${CUR_MB}M" "$SYSIMG"
resize2fs "$SYSIMG"
fsck_ok "$SYSIMG"

if [ -n "${SUDO_USER:-}" ]; then
    chown -R "$SUDO_USER:$SUDO_USER" "$ROOT_DIR/out"
fi

ls -lh "$SYSIMG"
echo "AEX_ROM_BUILD_OK: $SYSIMG"
