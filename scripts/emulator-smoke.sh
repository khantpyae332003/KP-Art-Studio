#!/usr/bin/env bash
set -euo pipefail
mkdir -p emulator-evidence
trap 'adb logcat -d -t 4000 > emulator-evidence/logcat.txt || true' EXIT
adb shell cmd connectivity airplane-mode enable
./gradlew --no-daemon :app:connectedDebugAndroidTest
adb shell am start -W -n com.kp.artstudio/.MainActivity
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb exec-out screencap -p > emulator-evidence/editor.png
