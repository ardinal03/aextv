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
chmod 666 "$SYSIMG"

echo "[2/6] Mounting system.img..."
mount -o loop,noatime,rw,sync "$SYSIMG" "$SYSDIR"

echo "[3/6] Stripping carrier bloatware, bootvideo, and legacy system apps..."
rm -rf "$SYSDIR/preinstall"
rm -f "$SYSDIR/media/bootvideo"
rm -rf "$SYSDIR/media/audio/ringtones/"* "$SYSDIR/media/audio/alarms/"* "$SYSDIR/media/audio/notifications/"*

for d in \
    app/apk app/AppInstaller app/AppsListApi app/AuthConfig app/Browser \
    app/FileBrowser app/HomeMediaCenter app/NetworkTest app/QuickSearchBox \
    app/SubtitleService app/ztehelper app/Camera2 app/Music \
    app/DownloadProviderUi app/BasicDreams app/Galaxy4 \
    app/HoloSpiralWallpaper app/LiveWallpapers app/LiveWallpapersPicker \
    app/NoiseField app/PhaseBeam app/SoundRecorder app/OpenWnn app/Miracast \
    priv-app/Gallery2 priv-app/Contacts priv-app/LiveTv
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

echo "[4/6] Installing AEX TV OS 1.0 core (Launcher, Settings, AEXTube, AEX Root, 2026 CAs)..."
sed -e 's/^ro\.wifi\.channels=.*/ro.wifi.channels=13/' \
    -e 's/^#service\.bootvideo=0/service.bootvideo=0/' \
    -e 's/^ro\.build\.display\.id=.*/ro.build.display.id=AEX TV OS 1.0/' \
    -e 's/^ro\.product\.model=.*/ro.product.model=AEX TV/' \
    -e 's/^ro\.product\.name=.*/ro.product.name=AEX_TV/' \
    -e 's/^net\.bt\.name=.*/net.bt.name=AEX TV/' \
    -e 's|^ro\.config\.wallpaper=.*|ro.config.wallpaper=/system/etc/default_wallpaper.png|' \
    "$BASE/build.prop.base" > "$SYSDIR/build.prop"
cat >> "$SYSDIR/build.prop" <<'EOF'

# AEX TV OS Locale, Timezone & Fast Boot
persist.sys.aex_lang=id
persist.sys.locale=id-ID
persist.sys.language=id
persist.sys.country=ID
persist.sys.timezone=Asia/Jakarta
ro.config.nocheckin=1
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

# AEX OS Core Apps (AEX Launcher + AEX Settings + AEXTube)
cp -f "$OUT_ASSETS/AEXLauncher.apk" "$SYSDIR/priv-app/AEXLauncher.apk"
cp -f "$OUT_ASSETS/AEXSettings.apk" "$SYSDIR/priv-app/AEXSettings.apk"
if [ -f "$AEXTUBE_APK" ]; then
    cp -f "$AEXTUBE_APK" "$SYSDIR/app/AEXTube.apk"
fi

# Boot hooks & middleware neutralization
sed 's/^ifconfig eth0/# ifconfig eth0/' "$BASE/init.post_boot.sh" > "$SYSDIR/bin/init.zte.post_boot.sh"
printf "\n/system/bin/loader.sh &\n" >> "$SYSDIR/bin/init.zte.post_boot.sh"

cat > "$SYSDIR/bin/zte_middleware.sh" <<'EOF'
#!/system/bin/sh
exit 0
EOF

ADB_KEY_LINE=""
[ -f "$ADB_PUB" ] && ADB_KEY_LINE="$(cat "$ADB_PUB")"
cat > "$SYSDIR/bin/loader.sh" <<EOF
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
e2fsck -f -y "$SYSIMG" || true

echo "[6/6] Packing system.img with +56MB free headroom..."
resize2fs -M "$SYSIMG"
e2fsck -f -y "$SYSIMG" || true
CUR_MB=$(( ($(stat -c%s "$SYSIMG") / 1048576) + 56 ))
truncate -s "${CUR_MB}M" "$SYSIMG"
resize2fs "$SYSIMG"
e2fsck -f -y "$SYSIMG" || true

if [ -n "${SUDO_USER:-}" ]; then
    chown -R "$SUDO_USER:$SUDO_USER" "$ROOT_DIR/out"
fi

ls -lh "$SYSIMG"
echo "AEX_ROM_BUILD_OK: $SYSIMG"
