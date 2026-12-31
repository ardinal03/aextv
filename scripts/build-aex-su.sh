#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"

NDK_DIR="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [ -z "$NDK_DIR" ]; then
    if [ -d "$SDK/ndk/28.2.13676358" ]; then
        NDK_DIR="$SDK/ndk/28.2.13676358"
    else
        NDK_DIR="$(ls -d "$SDK"/ndk/* 2>/dev/null | sort -V | tail -n1)"
    fi
fi

NDK_BIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$NDK_BIN/armv7a-linux-androideabi23-clang"
STRIP="$NDK_BIN/llvm-strip"
OUT="$ROOT_DIR/assets/out/aexsu"

if [ ! -x "$CC" ]; then
    echo "ERROR: Android NDK clang not found at $CC (set ANDROID_NDK_HOME or install NDK under $SDK/ndk/)" >&2
    exit 1
fi

mkdir -p "$(dirname "$OUT")"
"$CC" -O2 -Wall -Wextra -static "$ROOT_DIR/native/aex-su/aexsu.c" -o "$OUT"
"$STRIP" "$OUT"
file "$OUT"
ls -lh "$OUT"
echo "AEX_SU_BUILD_OK: $OUT"
