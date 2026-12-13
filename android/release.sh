#!/usr/bin/env bash
# Builds the signed Drift app: ./release.sh <gameVersion> [buildNo]
# Copies ../game/index.html into the app, runs the unit tests, builds the AAB (for Play) and APK (for installing directly).
set -euo pipefail
cd "$(dirname "$0")"
V="${1:?usage: ./release.sh <gameVersion> [buildNo]}"; B="${2:-0}"
[ -f keystore.properties ] || { echo "missing android/keystore.properties (see keystore.properties.example)"; exit 1; }
export ANDROID_HOME="${ANDROID_HOME:-/home/user/android-sdk}"
mkdir -p app/src/main/assets dist
cp ../game/index.html app/src/main/assets/index.html
grep -q "'Drift v$V audio log" app/src/main/assets/index.html || { echo "game/index.html is not v$V"; exit 1; }
./gradlew -q clean testDebugUnitTest bundleRelease assembleRelease -PgameVersion="$V" -PbuildNo="$B"
cp app/build/outputs/apk/release/app-release.apk "dist/Drift-$V.apk"
cp app/build/outputs/bundle/release/app-release.aab "dist/Drift-$V.aab"
BT="$ANDROID_HOME/build-tools/36.0.0"
"$BT/apksigner" verify --print-certs "dist/Drift-$V.apk" 2>/dev/null | grep -E "DN|SHA-256"
echo "built dist/Drift-$V.apk and dist/Drift-$V.aab"
