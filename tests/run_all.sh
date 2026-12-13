#!/usr/bin/env bash
# every automated check for Drift (game hook, web build, store assets, Android unit tests + lint, release outputs if built)
set -euo pipefail
cd "$(dirname "$0")/.."
export NODE_PATH="${NODE_PATH:-$(npm root -g)}"
node tests/t_web_build.js
node tests/t_hook_core.js
node tests/t_hook_extras.js
node tests/t_pause_shots.js "${V183:-}" >/dev/null && echo "t_pause_shots: ok"
node tests/t_store_assets.js
(cd android && ANDROID_HOME="${ANDROID_HOME:-/home/user/android-sdk}" ./gradlew -q testDebugUnitTest lint && echo "android unit tests + lint: ok")
if [ -f android/dist/Drift-184.apk ]; then node tests/t_release.js 184; fi
echo "ALL CHECKS PASSED"
