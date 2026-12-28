#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
NDK_BIN="$HOME/Android/Sdk/ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$NDK_BIN/armv7a-linux-androideabi23-clang"
STRIP="$NDK_BIN/llvm-strip"
OUT="$ROOT_DIR/assets/out/aexsu"

if [ ! -x "$CC" ]; then
    echo "ERROR: Android NDK clang not found at $CC"
    exit 1
fi

mkdir -p "$(dirname "$OUT")"
"$CC" -O2 -Wall -Wextra -static "$ROOT_DIR/native/aex-su/aexsu.c" -o "$OUT"
"$STRIP" "$OUT"
file "$OUT"
ls -lh "$OUT"
echo "AEX_SU_BUILD_OK: $OUT"
