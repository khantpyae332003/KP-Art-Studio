#!/usr/bin/env bash
set -euo pipefail
mkdir -p emulator-evidence
trap 'adb logcat -d -t 4000 > emulator-evidence/logcat.txt || true' EXIT
adb shell cmd connectivity airplane-mode enable
./gradlew --no-daemon :app:connectedDebugAndroidTest
adb pull /data/local/tmp/kp-editor.png emulator-evidence/editor.png
# The Gradle connected test task removes both packages after the test finishes.
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -W -n com.kp.artstudio/.MainActivity
adb exec-out screencap -p > emulator-evidence/launch.png
