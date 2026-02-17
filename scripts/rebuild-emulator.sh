#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK_PATH="$PROJECT_ROOT/app/build/outputs/apk/debug/app-debug.apk"
APP_ID="dk.marz.smsgateway"
MAIN_ACTIVITY=".MainActivity"

cd "$PROJECT_ROOT"

./gradlew assembleDebug

adb install -r "$APK_PATH"
adb shell am start -n "${APP_ID}/${MAIN_ACTIVITY}"
