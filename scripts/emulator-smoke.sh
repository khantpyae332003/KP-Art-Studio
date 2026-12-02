#!/usr/bin/env bash
set -euo pipefail
mkdir -p emulator-evidence
trap 'adb logcat -d -t 4000 > emulator-evidence/logcat.txt || true' EXIT
fixtures=app/src/androidTest/assets
curl -fLsS --retry 3 'https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/human_segmentation_pphumanseg/human_segmentation_pphumanseg_2023mar.onnx' -o "$fixtures/pphumanseg.onnx"
curl -fLsS --retry 3 'https://raw.githubusercontent.com/scikit-image/scikit-image/v0.25.2/skimage/data/astronaut.png' -o "$fixtures/astronaut.png"
(
  cd "$fixtures"
  sha256sum -c <<'CHECKSUMS'
552d8a984054e59b5d773d24b9b12022b22046ceb2bbc4c9aaeaceb36a9ddf24  pphumanseg.onnx
88431cd9653ccd539741b555fb0a46b61558b301d4110412b5bc28b5e3ea6cb5  astronaut.png
CHECKSUMS
)
adb shell cmd connectivity airplane-mode enable
./gradlew --no-daemon :app:connectedDebugAndroidTest
adb pull /data/local/tmp/kp-editor.png emulator-evidence/editor.png
# The Gradle connected test task removes both packages after the test finishes.
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -W -n com.kp.artstudio/.MainActivity
adb exec-out screencap -p > emulator-evidence/launch.png
python3 scripts/check-project-recovery.py | tee emulator-evidence/project-recovery.txt
