#!/usr/bin/env bash
# Build Apply Vault Android APK without Gradle (aapt2 + javac + d8 + apksigner).
# Usage: ./build.sh [release|debug]
set -euo pipefail
cd "$(dirname "$0")"

MODE="${1:-release}"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/36.0.0"
if [ ! -x "$BT/aapt2" ]; then
  BT="$(ls -d "$SDK/build-tools"/* | sort -V | tail -1)"
fi
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
[ -f "$ANDROID_JAR" ] || ANDROID_JAR="$SDK/platforms/android-35/android.jar"
[ -f "$ANDROID_JAR" ] || ANDROID_JAR="$SDK/platforms/android-36/android.jar"
[ -f "$ANDROID_JAR" ] || { echo "android.jar not found" >&2; exit 1; }

BUILD="build"
DIST="dist"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$DIST"

AAPT2="$BT/aapt2"
LINK_ARGS=(
  -o "$BUILD/unsigned-unaligned.apk"
  -I "$ANDROID_JAR"
  --manifest AndroidManifest.xml
  --java "$BUILD/gen"
  -A assets
  --min-sdk-version 26
  --target-sdk-version 34
  --version-code 3
  --version-name 1.2.0
)
if [ "$MODE" = "debug" ]; then
  LINK_ARGS+=(--debug-mode)
  OUT="$DIST/ApplyVault-1.2.0-debug.apk"
else
  OUT="$DIST/ApplyVault-1.2.0.apk"
fi

"$AAPT2" compile --dir res -o "$BUILD/res.zip"
"$AAPT2" link "${LINK_ARGS[@]}" "$BUILD/res.zip"

find src "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"

find "$BUILD/classes" -name '*.class' > "$BUILD/classes.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" @"$BUILD/classes.txt"

zip -q -j "$BUILD/unsigned-unaligned.apk" "$BUILD/dex/classes.dex"
"$BT/zipalign" -f -p 4 "$BUILD/unsigned-unaligned.apk" "$BUILD/unsigned.apk"

KS="keystore/applyvault-release.jks"
PASSFILE="keystore/applyvault-release.pass"
"$BT/apksigner" sign --ks "$KS" --ks-key-alias applyvault \
  --ks-pass "file:$PASSFILE" \
  --out "$OUT" "$BUILD/unsigned.apk"
"$BT/apksigner" verify --verbose "$OUT" > "$BUILD/apksigner-verify.txt"
"$BT/aapt2" dump badging "$OUT" | head -8

echo "Built: $OUT"
ls -lh "$OUT"
