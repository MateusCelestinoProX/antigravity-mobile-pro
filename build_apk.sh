#!/bin/bash
set -euo pipefail

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}"
BUILD_TOOLS="${ANDROID_BUILD_TOOLS:-$HOME/Library/Android/sdk/build-tools/34.0.0}"
ANDROID_JAR="${ANDROID_JAR:-$HOME/Library/Android/sdk/platforms/android-34/android.jar}"
export PATH="$JAVA_HOME/bin:$BUILD_TOOLS:$HOME/Library/Android/sdk/platform-tools:$PATH"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# Load local signing credentials from env or ~/.android/antigravity-mobile.env (never committed)
if [ -z "${KS_PATH:-}" ] && [ -f "$HOME/.android/antigravity-mobile.env" ]; then
  # shellcheck disable=SC1090
  source "$HOME/.android/antigravity-mobile.env"
fi

if [ -z "${KS_PATH:-}" ] || [ ! -f "$KS_PATH" ]; then
  echo "ERROR: Set KS_PATH, KS_ALIAS, KS_PASS, KEY_PASS (or create ~/.android/antigravity-mobile.env)." >&2
  exit 1
fi

echo "=== Building Google Antigravity Android (v3.2.0-pro) ==="
rm -rf build/classes build/dex build/gen build/compiled_res.zip build/app-res.apk build/app-with-dex.apk
mkdir -p build/classes build/dex build/gen dist

$BUILD_TOOLS/aapt2 compile --dir res -o build/compiled_res.zip

$BUILD_TOOLS/aapt2 link -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  -o build/app-res.apk \
  -A assets \
  build/compiled_res.zip \
  --java build/gen

javac --release 11 -cp "$ANDROID_JAR:build/gen" \
  -d build/classes \
  build/gen/com/mateuscelestino/antigravitymobile/R.java \
  src/com/mateuscelestino/antigravitymobile/KeepAliveService.java \
  src/com/mateuscelestino/antigravitymobile/SessionMigrator.java \
  src/com/mateuscelestino/antigravitymobile/MainActivity.java

$BUILD_TOOLS/d8 --release --min-api 26 --output build/dex --lib "$ANDROID_JAR" $(find build/classes -name "*.class")

cp build/app-res.apk build/app-with-dex.apk
(cd build/dex && zip -u ../app-with-dex.apk classes.dex >/dev/null)

$BUILD_TOOLS/zipalign -p -f 4 build/app-with-dex.apk dist/antigravity-mobile-pro-aligned.apk

export KS_PASS
export KEY_PASS="${KEY_PASS:-$KS_PASS}"

$BUILD_TOOLS/apksigner sign --ks "$KS_PATH" \
  --ks-key-alias "$KS_ALIAS" \
  --ks-pass "env:KS_PASS" \
  --key-pass "env:KEY_PASS" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out dist/antigravity-mobile-pro.apk \
  dist/antigravity-mobile-pro-aligned.apk

$BUILD_TOOLS/apksigner verify --verbose dist/antigravity-mobile-pro.apk
ls -lh dist/antigravity-mobile-pro.apk
