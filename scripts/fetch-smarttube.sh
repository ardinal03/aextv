#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
OUT_APK="$ROOT_DIR/assets/out/SmartTube.apk"

mkdir -p "$(dirname "$OUT_APK")"

echo "[1/2] Querying latest official SmartTube Stable (armeabi-v7a) release..."
URL="$(curl -fsSL "https://api.github.com/repos/yuliskov/SmartTube/releases?per_page=30" | python3 -c "
import sys, json
for rel in json.load(sys.stdin):
    for a in rel.get('assets', []):
        name = a.get('name', '').lower()
        if 'stable' in name and 'armeabi-v7a' in name and name.endswith('.apk'):
            print(a['browser_download_url'])
            sys.exit(0)
sys.exit(1)
")"

if [ -z "$URL" ]; then
    echo "ERROR: Could not locate SmartTube Stable armeabi-v7a APK release." >&2
    exit 1
fi

echo "[2/2] Downloading $URL -> $OUT_APK ..."
TMP_APK="${OUT_APK}.tmp"
curl -fL --progress-bar "$URL" -o "$TMP_APK"
mv -f "$TMP_APK" "$OUT_APK"
chmod 644 "$OUT_APK"
ls -lh "$OUT_APK"
echo "SMARTTUBE_FETCH_OK: $OUT_APK"
