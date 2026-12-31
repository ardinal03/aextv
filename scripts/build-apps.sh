#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
OUT_DIR="$ROOT_DIR/assets/out"

SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
if [ -d "$SDK/build-tools/35.0.0" ]; then
    BT="$SDK/build-tools/35.0.0"
else
    BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -n1)"
fi
if [ -f "$SDK/platforms/android-36/android.jar" ]; then
    PLATFORM="$SDK/platforms/android-36/android.jar"
else
    PLATFORM="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -n1)"
fi

if [ -z "${BT:-}" ] || [ ! -x "$BT/aapt2" ]; then
    echo "ERROR: Android SDK build-tools (aapt2) not found under $SDK" >&2
    exit 1
fi
if [ -z "${PLATFORM:-}" ] || [ ! -f "$PLATFORM" ]; then
    echo "ERROR: Android platform android.jar not found under $SDK" >&2
    exit 1
fi

# Auto-detect JDK (system, ~/.jdks, or Android Studio JBR)
if ! command -v javac >/dev/null 2>&1; then
    for cand in \
        "$HOME/.local/share/JetBrains/Toolbox/apps/android-studio/jbr" \
        "$HOME"/.jdks/*; do
        if [ -x "$cand/bin/javac" ]; then
            export JAVA_HOME="$cand"
            export PATH="$cand/bin:$PATH"
            break
        fi
    done
fi

# Auto-detect Kotlin compiler (KOTLIN_HOME, PATH, or Android Studio bundled kotlinc)
KOTLINC="$(command -v kotlinc 2>/dev/null || true)"
if [ -n "${KOTLIN_HOME:-}" ] && [ -x "$KOTLIN_HOME/bin/kotlinc" ]; then
    KOTLINC="$KOTLIN_HOME/bin/kotlinc"
elif [ -z "$KOTLINC" ]; then
    for cand in \
        "$HOME/.local/share/JetBrains/Toolbox/apps/android-studio/plugins/Kotlin/kotlinc" \
        /usr/share/kotlinc \
        /opt/kotlinc; do
        if [ -x "$cand/bin/kotlinc" ]; then
            KOTLIN_HOME="$cand"
            KOTLINC="$cand/bin/kotlinc"
            break
        fi
    done
fi
if [ -z "${KOTLIN_HOME:-}" ] && [ -n "$KOTLINC" ]; then
    KOTLIN_HOME="$(cd "$(dirname "$(readlink -f "$KOTLINC")")/.." && pwd)"
fi
KOTLIN_STDLIB="${KOTLIN_HOME:-}/lib/kotlin-stdlib.jar"

mkdir -p "$OUT_DIR"

# Resolve signing keystore via env vars (or local dev keystore / ephemeral CI keystore)
KEYSTORE="${AEXTV_KEYSTORE_PATH:-$ROOT_DIR/apps/aex-tv.jks}"
KS_ALIAS="${AEXTV_KEY_ALIAS:-aextv}"
KS_PASS="${AEXTV_KEYSTORE_PASSWORD:-}"
KEY_PASS="${AEXTV_KEY_PASSWORD:-$KS_PASS}"

if [ ! -f "$KEYSTORE" ] && [ -f "$ROOT_DIR/apps/aex-launcher/aex-tv.jks" ]; then
    mv "$ROOT_DIR/apps/aex-launcher/aex-tv.jks" "$KEYSTORE"
fi
if [ ! -f "$KEYSTORE" ]; then
    # Ephemeral local/CI debug signing key (never committed to Git)
    KS_PASS="${KS_PASS:-android}"
    KEY_PASS="${KEY_PASS:-$KS_PASS}"
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass "$KS_PASS" \
        -keypass "$KEY_PASS" \
        -alias "$KS_ALIAS" \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -dname "CN=AEX TV, O=AEX Ecosystem, C=ID" >/dev/null 2>&1
elif [ -z "$KS_PASS" ]; then
    echo "ERROR: $KEYSTORE exists; set AEXTV_KEYSTORE_PASSWORD (and optionally AEXTV_KEY_PASSWORD / AEXTV_KEY_ALIAS)." >&2
    exit 1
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
    if [ -d "$APP_DIR/res" ]; then
        cp -r "$APP_DIR/res/"* "$BUILD_DIR/res/"
    fi

    python3 - <<PYEOF
import math, pathlib
from PIL import Image, ImageDraw, ImageFont

def get_font(size):
    for p in (
        "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf",
        "/usr/share/fonts/truetype/ubuntu/Ubuntu-B.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    ):
        if pathlib.Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

img = Image.new("RGBA", (192, 192), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
if "$ICON_KIND" == "launcher":
    d.rounded_rectangle((6, 6, 185, 185), radius=24, fill=(9, 9, 11, 255), outline=(34, 197, 94, 255), width=6)
    f = get_font(56)
    b = d.textbbox((0, 0), "AEX", font=f)
    d.text(((192 - (b[2]-b[0])) // 2 - b[0], 46 - b[1]), "AEX", font=f, fill=(255, 255, 255, 255))
    d.rounded_rectangle((58, 120, 134, 154), radius=6, fill=(34, 197, 94, 255))
    f2 = get_font(24)
    b2 = d.textbbox((0, 0), "TV", font=f2)
    d.text(((192 - (b2[2]-b2[0])) // 2 - b2[0], 124 - b2[1]), "TV", font=f2, fill=(5, 46, 22, 255))
else:
    d.rounded_rectangle((6, 6, 185, 185), radius=24, fill=(9, 9, 11, 255), outline=(34, 197, 94, 255), width=6)
    cx, cy = 96, 96
    for i in range(8):
        ang = math.radians(i * 45)
        px = cx + math.cos(ang) * 48
        py = cy + math.sin(ang) * 48
        d.ellipse((px - 11, py - 11, px + 11, py + 11), fill=(34, 197, 94, 255))
    d.ellipse((cx - 44, cy - 44, cx + 44, cy + 44), fill=(255, 255, 255, 255))
    d.ellipse((cx - 21, cy - 21, cx + 21, cy + 21), fill=(9, 9, 11, 255))
    d.ellipse((cx - 10, cy - 10, cx + 10, cy + 10), fill=(34, 197, 94, 255))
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

    find "$APP_DIR/src" -name "*.kt" > "$BUILD_DIR/kt_sources.txt"
    find "$APP_DIR/src" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/java_sources.txt"
    mapfile -t KT_FILES < "$BUILD_DIR/kt_sources.txt"
    mapfile -t JAVA_FILES < "$BUILD_DIR/java_sources.txt"

    if [ "${#KT_FILES[@]}" -gt 0 ]; then
        if [ -z "$KOTLINC" ] || [ ! -x "$KOTLINC" ]; then
            echo "ERROR: kotlinc not found (set KOTLIN_HOME or install kotlinc on PATH)" >&2
            exit 1
        fi
        "$KOTLINC" \
            -jvm-target 1.8 \
            -no-reflect \
            -classpath "$PLATFORM" \
            -d "$BUILD_DIR/classes" \
            "${KT_FILES[@]}" \
            "${JAVA_FILES[@]}"

        if [ "${#JAVA_FILES[@]}" -gt 0 ]; then
            javac --release 8 -Xlint:none -classpath "$PLATFORM:$BUILD_DIR/classes:$KOTLIN_STDLIB" \
                -d "$BUILD_DIR/classes" "${JAVA_FILES[@]}"
        fi

        cat > "$BUILD_DIR/r8.pro" <<'PROEOF'
-dontobfuscate
-dontwarn kotlin.**
-dontwarn org.jetbrains.**
-dontwarn java.lang.invoke.**
-keep public class * extends android.app.Activity { *; }
-keep public class * extends android.content.BroadcastReceiver { *; }
-keep public class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
}
-keepclassmembers class **.R$* {
    public static <fields>;
}
PROEOF

        jar cf "$BUILD_DIR/app-classes.jar" -C "$BUILD_DIR/classes" .
        java -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
            --release \
            --min-api 23 \
            --lib "$PLATFORM" \
            --pg-conf "$BUILD_DIR/r8.pro" \
            --output "$BUILD_DIR/dex" \
            "$BUILD_DIR/app-classes.jar" "$KOTLIN_STDLIB"
    else
        javac --release 8 -Xlint:all,-options,-deprecation -classpath "$PLATFORM" \
            -d "$BUILD_DIR/classes" "${JAVA_FILES[@]}"
        mapfile -t CLASS_FILES < <(find "$BUILD_DIR/classes" -name "*.class")
        "$BT/d8" --min-api 23 --lib "$PLATFORM" --output "$BUILD_DIR/dex" \
            "${CLASS_FILES[@]}"
    fi

    (cd "$BUILD_DIR/dex" && zip -q "$BUILD_DIR/unaligned.apk" classes*.dex)
    "$BT/zipalign" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk"

    "$BT/apksigner" sign \
        --ks "$KEYSTORE" \
        --ks-pass "pass:$KS_PASS" \
        --key-pass "pass:$KEY_PASS" \
        --ks-key-alias "$KS_ALIAS" \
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
