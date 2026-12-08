#!/bin/sh
# Explicit, offline rebuild only; never downloads sources or installs/runs plugins.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
: "${QUICKJS_DIR:?Set QUICKJS_DIR to a clean quickjs-ng checkout}"
: "${CC:?Set CC to an Android arm64 compiler (or a cross-compiler wrapper)}"
PIN=6ec23107805f2bec02cd06d70eceee037c6095b9
[ "$(git -C "$QUICKJS_DIR" rev-parse HEAD)" = "$PIN" ] || { echo 'QuickJS revision mismatch' >&2; exit 1; }
[ -z "$(git -C "$QUICKJS_DIR" status --porcelain)" ] || { echo 'QuickJS checkout is not clean' >&2; exit 1; }
OUT=${OUTPUT_DIR:-"$ROOT/app/src/main/jniLibs/arm64-v8a"}
mkdir -p "$OUT"
TMP=$(mktemp "$OUT/.eta_quickjs.XXXXXX.so")
trap 'rm -f "$TMP"' EXIT HUP INT TERM
# The upstream prebuilt uses 4 KiB LOAD alignment. Rebuild with 16 KiB support.
"$CC" -O2 -fPIC -shared -std=gnu11 -D_GNU_SOURCE -fvisibility=hidden \
  -Wno-sign-compare -Wno-missing-field-initializers -Wno-unused-parameter \
  -Wno-implicit-fallthrough -Wl,-z,max-page-size=16384 -I"$QUICKJS_DIR" \
  "$QUICKJS_DIR/quickjs.c" "$QUICKJS_DIR/dtoa.c" \
  "$QUICKJS_DIR/libregexp.c" "$QUICKJS_DIR/libunicode.c" \
  "$ROOT/scripts/native/quickjs/eta_quickjs_jni.c" -lm -llog -o "$TMP"
"${READELF:-readelf}" -h "$TMP" | grep -q 'AArch64'
"${STRIP:-llvm-strip}" --strip-unneeded "$TMP"
mv "$TMP" "$OUT/libeta_quickjs.so"
cp "$QUICKJS_DIR/LICENSE" "$ROOT/app/src/main/assets/licenses/quickjs-ng-MIT.txt"
"${READELF:-readelf}" -lW "$OUT/libeta_quickjs.so"
