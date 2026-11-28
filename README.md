# KP Art Studio

**Free, open-source, offline-first Android creative editor.** An original community project inspired by professional editing workflows, not a copy of PicsArt.

![Android APK](https://github.com/khantpyae332003/KP-Art-Studio/actions/workflows/android.yml/badge.svg)

## Alpha 0.1.0
Native Java Android editor, no mandatory login, API key, network access or watermark.
Implemented in source: photo import/preview, brightness, four filters, preset center crop, rotation/flip, bottom-center multilingual text using Android fonts, three-step undo/redo, PNG/JPEG export and original icon. Build and device testing must be verified separately.

## Download / build
Open [Actions](https://github.com/khantpyae332003/KP-Art-Studio/actions), select a run with a successful Assemble debug APK and APK upload step, then download its debug artifact. Check the lint status separately. Debug builds are for testing only. No stable release yet.
Local build: JDK 17, Gradle 8.9, Android SDK 35; run `gradle :app:assembleDebug :app:lintDebug`. No Gradle wrapper yet. Target SDK 35; debug APK is for sideload testing, not a production release.

## Roadmap
1. Verify build, install and editing on Android 15 and other devices.
2. Non-destructive layers, save/reopen projects, crop gestures and movable/styled text.
3. Drawing, collage, templates, masks, offline AI segmentation and enhancement.
4. Accessibility, localization, performance, signed stable release.

## Join the community
Volunteer Android developers, UI/UX designers, image-processing contributors, translators and testers are welcome. See [CONTRIBUTING](CONTRIBUTING.md) and [open issues](https://github.com/khantpyae332003/KP-Art-Studio/issues). No paid employment is offered. Keep communication in public technical issues and pull requests; do not post private data or credentials.

## Limitations
2048px import cap, flattened edits, three-step history, no persistent projects, layers, brush, AI or arbitrary crop yet. Activity recreation can lose unsaved edits. Myanmar and Thai text support needs on-device verification.

## License
GPL-3.0. See LICENSE.
