#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
OUT_DIR="$ROOT_DIR/assets/out"
KEYSTORE="$ROOT_DIR/apps/aex-tv.jks"

SDK="$HOME/Android/Sdk"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-36/android.jar"

mkdir -p "$OUT_DIR"

# Move existing launcher keystore if present
if [ ! -f "$KEYSTORE" ] && [ -f "$ROOT_DIR/apps/aex-launcher/aex-tv.jks" ]; then
    mv "$ROOT_DIR/apps/aex-launcher/aex-tv.jks" "$KEYSTORE"
fi
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass aextv2026 \
        -keypass aextv2026 \
        -alias aextv \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -dname "CN=AEX TV, O=AEX Ecosystem, C=ID" >/dev/null 2>&1
fi

build_apk() {
    local APP_NAME="$1"
    local APP_DIR="$ROOT_DIR/apps/$2"
    local OUT_APK="$OUT_DIR/$3"
    local ICON_KIND="$4"
    local BUILD_DIR="$APP_DIR/build"

    echo "=== Building $APP_NAME ==="
    rm -rf "$BUILD_DIR"
    mkdir -p "$BUILD_DIR/res/mipmap-xhdpi" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex"

    python3 - <<PYEOF
import math
from PIL import Image, ImageDraw, ImageFont
img = Image.new("RGBA", (192, 192), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
if "$ICON_KIND" == "launcher":
    d.rounded_rectangle((6, 6, 185, 185), radius=28, fill=(14, 20, 32, 255), outline=(79, 140, 255, 255), width=6)
    f = ImageFont.truetype("/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf", 56)
    b = d.textbbox((0, 0), "AEX", font=f)
    d.text(((192 - (b[2]-b[0])) // 2 - b[0], 46 - b[1]), "AEX", font=f, fill=(248, 250, 252, 255))
    d.rounded_rectangle((58, 120, 134, 154), radius=8, fill=(56, 189, 248, 255))
    f2 = ImageFont.truetype("/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf", 24)
    b2 = d.textbbox((0, 0), "TV", font=f2)
    d.text(((192 - (b2[2]-b2[0])) // 2 - b2[0], 124 - b2[1]), "TV", font=f2, fill=(7, 10, 16, 255))
else:
    # Crisp AEX Settings vector-like gear icon on electric blue-cyan badge
    d.rounded_rectangle((6, 6, 185, 185), radius=28, fill=(18, 34, 66, 255), outline=(56, 189, 248, 255), width=6)
    cx, cy = 96, 96
    for i in range(8):
        ang = math.radians(i * 45)
        px = cx + math.cos(ang) * 48
        py = cy + math.sin(ang) * 48
        d.ellipse((px - 11, py - 11, px + 11, py + 11), fill=(79, 140, 255, 255))
    d.ellipse((cx - 44, cy - 44, cx + 44, cy + 44), fill=(248, 250, 252, 255))
    d.ellipse((cx - 21, cy - 21, cx + 21, cy + 21), fill=(18, 34, 66, 255))
    d.ellipse((cx - 10, cy - 10, cx + 10, cy + 10), fill=(56, 189, 248, 255))
img.save("$BUILD_DIR/res/mipmap-xhdpi/ic_launcher.png")
PYEOF

    "$BT/aapt2" compile --dir "$BUILD_DIR/res" -o "$BUILD_DIR/res.zip"
    "$BT/aapt2" link \
        -o "$BUILD_DIR/unaligned.apk" \
        -I "$PLATFORM" \
        --manifest "$APP_DIR/AndroidManifest.xml" \
        --java "$BUILD_DIR/gen" \
        --min-sdk-version 23 \
        --target-sdk-version 23 \
        "$BUILD_DIR/res.zip"

    find "$APP_DIR/src" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
    javac --release 8 -Xlint:all,-options,-deprecation -classpath "$PLATFORM" -d "$BUILD_DIR/classes" @"$BUILD_DIR/sources.txt"
    "$BT/d8" --min-api 23 --lib "$PLATFORM" --output "$BUILD_DIR/dex" $(find "$BUILD_DIR/classes" -name "*.class")
    (cd "$BUILD_DIR/dex" && zip -q "$BUILD_DIR/unaligned.apk" classes.dex)
    "$BT/zipalign" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk"

    "$BT/apksigner" sign \
        --ks "$KEYSTORE" \
        --ks-pass pass:aextv2026 \
        --key-pass pass:aextv2026 \
        --ks-key-alias aextv \
        --v1-signing-enabled true \
        --v2-signing-enabled true \
        --min-sdk-version 23 \
        --out "$OUT_APK" \
        "$BUILD_DIR/aligned.apk"

    "$BT/apksigner" verify --min-sdk-version 23 "$OUT_APK"
    ls -lh "$OUT_APK"
}

build_apk "AEX Launcher" "aex-launcher" "AEXLauncher.apk" "launcher"
build_apk "AEX Settings" "aex-settings" "AEXSettings.apk" "settings"
echo "ALL_AEX_APPS_BUILT_OK!"
