# KP Art Studio

**Free, open-source, offline-first Android creative editor.** An original community project inspired by professional editing workflows, not a copy of PicsArt.

![Android APK](https://github.com/khantpyae332003/KP-Art-Studio/actions/workflows/android.yml/badge.svg)

## Alpha 0.2.0
Native Java Android editor (Android framework only, no third-party libraries), no login, API key, network permission, ads or watermark. Original design and icons drawn in code.

### Features in 0.2.0
- **Home:** edit a photo, blank canvas (1:1, 4:5, 9:16, 16:9 in any colour), collage.
- **Collage:** 2–6 photos, several grid layouts per photo count, aspect ratios, spacing, rounded cells, background colour, drag inside a cell to reposition, shuffle, then continue in the editor.
- **Canvas:** pinch-zoom and pan, double-tap to reset, hold the compare button to see the original, undo/redo up to 20 steps (oldest steps are dropped earlier if memory runs low).
- **Crop & tools:** free crop with draggable corners/edges and presets (original, 1:1, 4:5, 3:4, 2:3, 9:16, 16:9, 3:2), rotate 90°, straighten slider (±45° with auto-fill), flip horizontal/vertical, resize, Fit to 1:1/4:5/9:16/16:9/3:4 on a blurred or solid-colour background.
- **Adjust (live preview):** brightness, contrast, saturation, exposure, warmth, tint, highlights, shadows, fade, vignette, sharpen, blur.
- **Effects:** 24 effects with thumbnail previews and an intensity slider (B&W, Sepia, Vintage, Cool, Warm, Lomo, Noir, Pop, Fade, Film, Cross, Duotone, Posterize, Pixelate, Sketch, Emboss, Glitch, Halftone, Soft blur, Invert, Solarize, Glow, Neon, Mono tint).
- **Text:** movable/pinch-scalable/rotatable text with a rotate-scale handle, edit (double-tap), 11 system typefaces, colour palette and custom colour, outline, shadow, background box, opacity, alignment. Uses StaticLayout for Myanmar and Thai shaping.
- **Stickers:** built-in emoji stickers and photo stickers from the gallery; move/scale/rotate, opacity, flip, duplicate, delete, bring to front/send to back.
- **Draw:** brush, eraser (only erases its own drawing layer), line, rectangle, circle, arrow; colour, size and opacity.
- **Frames:** solid, polaroid, double line, film strip, dashed, shadow card and neon frames with width, colour and rounded corners.
- **Layers:** text, stickers and drawings stay editable until merged or exported; layer list to select, show/hide, reorder, delete or merge.
- **Save & share:** PNG (lossless) or JPG with a quality slider via the system file picker, save to Pictures/KP Art Studio, share through the Android share sheet (no FileProvider; uses MediaStore).
- English and Burmese (မြန်မာ) interface; app name stays "KP Art Studio".

## Download / build
Open [Actions](https://github.com/khantpyae332003/KP-Art-Studio/actions), select a run with a successful Assemble debug APK and APK upload step, then download its debug artifact. Check the lint status separately. Debug builds are for testing only. No stable release yet.
Local build: JDK 17, Gradle 8.9, Android SDK 35; run `gradle :app:assembleDebug :app:lintDebug`. No Gradle wrapper yet. Target SDK 35; debug APK is for sideload testing, not a production release.

## Roadmap
1. Verify build, install and editing on Android 15 and other devices.
2. Save/reopen projects, more fonts, curves/HSL, masks and blend modes.
3. Drawing, collage, templates, masks, offline AI segmentation and enhancement.
4. Accessibility, localization, performance, signed stable release.

## Join the community
Volunteer Android developers, UI/UX designers, image-processing contributors, translators and testers are welcome. See [CONTRIBUTING](CONTRIBUTING.md) and [open issues](https://github.com/khantpyae332003/KP-Art-Studio/issues). No paid employment is offered. Keep communication in public technical issues and pull requests; do not post private data or credentials.

## Limitations
- Photos are capped at 2048 px on the long side; adjust, effects, crop/rotate/resize/fit and frames are applied to the photo pixels (text, stickers and drawings stay editable layers until merged). Frames merge layers into the photo.
- No saved projects yet: closing the editor or the system killing the app loses unsaved work. Rotation is handled without restarting the editor.
- No AI tools (background removal, enhance), no curves/HSL, no masks or blend modes, no font downloads, no templates, no video.
- Effect and adjust previews are computed on a downscaled copy, so very fine detail (sharpen, grain) can look slightly different at full size.
- Large images on low-memory phones can fail to process; the app shows a message instead of crashing where it can.
- Myanmar and Thai rendering depends on the fonts installed on the device and still needs wider on-device testing.
- Debug builds only; built and lint-checked in CI, not yet tested across many devices.

## License
GPL-3.0. See LICENSE.
