#!/usr/bin/env bash
# Builds the byedpi proxy as a PIE executable for every ABI and places it into jniLibs
# (named lib*.so so that the installer extracts it into nativeLibraryDir).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/app/src/main/jni/byedpi"
OUT="$ROOT/app/src/main/jniLibs"
NDK="${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME}"
API=26
TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"

declare -A TRIPLE=(
  [arm64-v8a]=aarch64-linux-android
  [armeabi-v7a]=armv7a-linux-androideabi
  [x86]=i686-linux-android
  [x86_64]=x86_64-linux-android
)
SOURCES=(packets.c main.c conev.c proxy.c desync.c mpool.c extend.c)

for abi in "${!TRIPLE[@]}"; do
  mkdir -p "$OUT/$abi"
  (cd "$SRC" && "$TC/${TRIPLE[$abi]}${API}-clang" \
    -D_DEFAULT_SOURCE -I. -std=c99 -O2 -fPIE -pie \
    -fstack-protector-strong -D_FORTIFY_SOURCE=2 \
    -ffile-prefix-map="$SRC"=. \
    -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 \
    -Wl,-z,relro,-z,now -Wl,--build-id=none -s \
    "${SOURCES[@]}" -o "$OUT/$abi/libbyedpi.so")
  echo "built $abi"
done
