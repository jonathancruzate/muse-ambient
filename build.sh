#!/usr/bin/env bash
# Framework-only build (no Gradle, no AndroidX), reusing the shield-wifi-sense
# toolchain read-only: JDK 17 + build-tools 34 + android-11 (API 30) platform
# jar, matching the Shield TV. Same pattern as muse-gadget-shield/build.sh.
set -euo pipefail
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOOLCHAIN_DIR="$HOME/workspace/shield-wifi-sense/.toolchain"
JDK_HOME="$(find "$TOOLCHAIN_DIR" -maxdepth 1 -type d -name 'jdk*' | head -n 1)"
BUILD_TOOLS="$TOOLCHAIN_DIR/android-14"
PLATFORM_JAR="$TOOLCHAIN_DIR/android-11/android.jar"
export JAVA_HOME="$JDK_HOME"; export PATH="$JAVA_HOME/bin:$BUILD_TOOLS:$PATH"
BUILD_DIR="$PROJECT_DIR/app/build"; GEN_DIR="$BUILD_DIR/generated"; OBJ_DIR="$BUILD_DIR/intermediates/javac"; DEX_DIR="$BUILD_DIR/intermediates/dex"; APK_DIR="$BUILD_DIR/outputs/apk/debug"
rm -rf "$BUILD_DIR"; mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$APK_DIR" "$PROJECT_DIR/.toolchain"
echo "[1/5] aapt2 compile..."
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/app/src/main/res" -o "$BUILD_DIR/resources.zip"
# assets must be linked explicitly
echo "[2/5] aapt2 link + R.java..."
"$BUILD_TOOLS/aapt2" link -I "$PLATFORM_JAR" --manifest "$PROJECT_DIR/app/src/main/AndroidManifest.xml" --java "$GEN_DIR" -A "$PROJECT_DIR/app/src/main/assets" -o "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/resources.zip"
echo "[3/5] javac..."
# v0.6.0 optional Shizuku boost: vendored official dev.rikka.shizuku
# 13.1.5 extracted classes.jar set in app/libs (local-only build
# input; AAR+POM provenance in app/libs-src, hashes in
# docs/v0.6.0-shizuku-boost-2026-12-22.md). No AndroidX added.
LIB_JARS=("$PROJECT_DIR"/app/libs/shizuku-*-13.1.5.jar)
if [[ ${#LIB_JARS[@]} -ne 4 ]]; then echo "GUARD FAIL: expected 4 shizuku jars in app/libs, found ${#LIB_JARS[@]}" >&2; exit 1; fi
LIB_CP="$(printf '%s:' "${LIB_JARS[@]}")"; LIB_CP="${LIB_CP%:}"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 1.8 -target 1.8 -bootclasspath "$PLATFORM_JAR" -classpath "$PLATFORM_JAR:$LIB_CP" -d "$OBJ_DIR" "$GEN_DIR/com/jonathancruzate/museambient/R.java" "$PROJECT_DIR"/app/src/main/java/com/jonathancruzate/museambient/*.java
echo "[4/5] d8..."
CLASS_FILES=(); while IFS= read -r -d '' f; do CLASS_FILES+=("$f"); done < <(find "$OBJ_DIR" -name "*.class" -print0)
"$BUILD_TOOLS/d8" --lib "$PLATFORM_JAR" --min-api 26 --output "$DEX_DIR" "${CLASS_FILES[@]}" "${LIB_JARS[@]}"
# Guard: the dex must define the app boost classes and the Shizuku
# client/provider (a silently dropped jar would ship a boost that
# crashes on first use), and must define no AndroidX class.
"$BUILD_TOOLS/dexdump" -f "$DEX_DIR/classes.dex" > "$BUILD_DIR/dexdump.txt"
for cls in "Lcom/jonathancruzate/museambient/ShizukuBoost;" \
           "Lcom/jonathancruzate/museambient/BoostUserService;" \
           "Lrikka/shizuku/Shizuku;" \
           "Lrikka/shizuku/ShizukuProvider;"; do
  grep -q "Class descriptor.*$cls" "$BUILD_DIR/dexdump.txt" \
    || { echo "GUARD FAIL: $cls missing from dex" >&2; exit 1; }
done
if grep -q "Class descriptor.*Landroidx/" "$BUILD_DIR/dexdump.txt"; then
  echo "GUARD FAIL: AndroidX class defined in dex" >&2; exit 1
fi
echo "dex guards passed"
echo "[5/5] package + sign..."
cp "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/with-dex.apk"
(cd "$DEX_DIR" && zip -q -u "$BUILD_DIR/with-dex.apk" classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$BUILD_DIR/with-dex.apk" "$APK_DIR/muse-ambient-unsigned.apk"
KEYSTORE="$PROJECT_DIR/.toolchain/debug.keystore"
if [[ ! -f "$KEYSTORE" ]]; then "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1; fi
FINAL_APK="$APK_DIR/muse-ambient-debug.apk"
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$FINAL_APK" "$APK_DIR/muse-ambient-unsigned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose "$FINAL_APK" | head -n 5
cp "$FINAL_APK" "$PROJECT_DIR/Muse-Ambient-0.6.0.apk"
echo "SUCCESS: $FINAL_APK"; sha256sum "$FINAL_APK"
