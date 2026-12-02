# Test report

## Baseline and environment

Alpha 01 commit 0d58a81f579d2d21e2d0fd5b08be21987451848f passed its original GitHub run and a fresh local build with Temurin JDK 17, Gradle 8.9 and Android SDK 35. Baseline Lint reported 0 errors and 3 warnings. Local setup initially needed the full JDK, SDK packages and the system CA trust store for the existing network proxy.

- [Original Alpha 01 run](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46104186518)
- [Passing Alpha 02 cutout checkpoint, including actual screenshots](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46239955496)

The Android 15 test environment uses a Google APIs x86_64 emulator on GitHub hosted Ubuntu with airplane mode enabled. Test files are synthetic. Activity import/export tests exercise the picker result boundary using local test URIs. Interactive system picker navigation was not exercised.

## Acceptance coverage

| QA | Evidence and remaining coverage |
|---|---|
| QA-01 | Emulator install and activity launch. Physical phone and icon review pending. |
| QA-02 | Synthetic PNG import. JPEG, WebP, EXIF permutations and malformed media coverage pending. |
| QA-03 | 90° rotation dimensions exercised through the UI. Multi-density zoom, pan and handle checks pending. |
| QA-04 | Opacity, hidden-layer behavior and Multiply pixels exercised with the renderer. Full inspector interactions pending. |
| QA-05 | Brightness, contrast, saturation and presets implemented. Slider acceptance coverage pending. |
| QA-06 | Rotate → undo → redo verified through activity buttons and exported output. Cancel and redo invalidation tests pending. |
| QA-07 | Blank project reopen, saved image scene, editable bundle and source data exercised. Process-death and interrupted-write cases pending. |
| QA-08 | Mixed Myanmar, Thai and English strings round-trip. Glyph shaping, wrapping and type export verification pending. |
| QA-09 | Simple pen implemented. Stylus and brush suite pending. |
| QA-10 | Mask erasure and restoration preserve source pixels and round-trip a manifest. Feathering and selection pending. |
| QA-11 / QA-12 | Collage, templates, quick and batch workflows pending. |
| QA-13 / QA-17 | No model or network permission. Emulator editor smoke runs in airplane mode. |
| QA-14 / QA-15 | Inference and video pending. |
| QA-16 | PNG reopened with expected dimensions, color and alpha. Additional formats and metadata checks pending. |
| QA-18 | Activity finishes and reopens its last document. Full OS process death, rotation and storage recovery pending. |
| QA-19 | English, Burmese and Thai resources present. Human translation, TalkBack, IME and font-scale checks pending. |
| QA-20 | Debug package/version/signature on each CI build. Compatible upgrade and physical install remain untested. |
| QA-21 | Bundle rejects non-allowlisted parent paths. Decompression stress and additional hostile inputs pending. |
| QA-22 | Import, rotate, undo, redo and PNG export covered. Wider Alpha 01 regression pending. |

Physical Android device, including vivo V27 — NOT TESTED. Unsupported feature rows remain in the parity denominator.

## Final Alpha 02 evidence

- Application assembly and both CI jobs passed at 7d3f39018d630afcdebadb3685b3d5a78c7b8621. The CI wrapper is checksum-pinned. [Run 46240310876](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240310876)
- Unit tests 2/2 and instrumentation tests 7/7 passed. Android Lint reported 0 errors and 4 warnings in CI. The remaining warnings are the target SDK notice, two test dependency updates and the programmatic custom view constructor. [Static and unit reports](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240310876/artifacts/15301513618)
- Automated Android 15 launch reported adb TotalTime 828 ms for a single launch. The latest synthetic 2.1 MP and 12 MP renders plus PNG encodes took 210 ms and 678 ms respectively. [Runtime reports, logs and screenshots](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240310876/artifacts/15302001867)
- Independently downloaded APK ZIP integrity, manifest, no requested permissions, Android debug v2 signature and SHA-256 were verified. The emulator tests the same source in a separately signed build. The original Alpha 01 CI certificate differs, so the new CI APK cannot update that specific installed APK in place.
- APK filename KP-Art-Studio-v0.2.0-debug-universal.apk, 77,016 bytes, SHA-256 afcd19433081185c2d0b90278bc02bcbab11aa0997e8d07b1b3ddcf8c021c870. Package com.kp.artstudio, version code 2, minimum API 26, target and compile API 35, universal with no native libraries. [APK artifact ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240310876/artifacts/15301283906)

## Earlier large export checkpoint

Android 15 emulator run 46240134527 passed all 7 instrumentation tests, including project duplication, trash/restore/permanent deletion and two-layer PNG export.

| Synthetic scene | Render + encode | PNG size |
|---|---:|---:|
| 1920 × 1080 | 95 ms | 10,618 bytes |
| 4000 × 3000 | 556 ms | 53,286 bytes |

Each row is a single run on a solid-color fixture. Cold launch distributions, interaction p50/p95, peak process memory and a comparable Alpha 01 performance baseline were not measured. These values are emulator observations.

[Instrumentation reports, screenshot and logs](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240134527/artifacts/15300964814)

## Phone checklist

1. Install the debug APK on the vivo V27 if the device accepts its signature. Preserve existing project backups before any upgrade attempt.
2. Turn on airplane mode and open a local PNG or JPEG. Expect a preview without signup or any model prompt.
3. Add text using Myanmar and Thai characters, rotate a photo layer, undo and redo. Close and reopen the editor. Expect the last saved scene and editable layers.
4. Erase a spot with Cutout, restore part of it and export PNG. Reopen the export and check the expected crop, text, color and transparent area.
5. Check gesture navigation, system bars, keyboard, landscape and large text. Record observed results and Android build in issue #1.

## Alpha 03 build evidence

Application source 7235e12d97651293d1db09ee9fde0ef2b2038859, version 0.3.0, version code 3. GitHub Actions built universal and ARM64 packages. The debug APK was independently downloaded and checked for signature, ZIP integrity, SHA-256, package ID, SDK bounds, manifest permissions and 16 KiB ZIP/ELF alignment.

The ARM64 package is 18,635,941 bytes, SHA-256 88261830c9f45489d9024ec003a8b56c816e1bfeeb539090efc0f664f29e95bb. Package com.kp.artstudio, minimum API 26, target/compile API 35. The APK requests no permissions and contains neither model weights nor instrumentation assets.

- [APK artifacts and CI](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651)
- [ARM64 APK ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651/artifacts/15317065626)
- [Universal APK ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651/artifacts/15317010912)
- Unit 4/4, Lint 0 errors and 5 warnings. [Reports](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651/artifacts/15316582779)

A differently signed Android 15 x86_64 emulator build exercises the same application source. Physical Android testing and a compatible upgrade from the prior CI-signed Alpha 02 are pending. The two supplied debug packages have different certificates. Do not clear the older app's data to test an update.

The 2026-11-29.2 inventory keeps 364 overall rows, including incomplete workflows. Advanced video, restoration, full template assets, project migrations and device performance remain open. [Feature matrix](FEATURE_PARITY_MATRIX.md)

Android 15 instrumentation passed 24/24 with zero skips. [Emulator logs and screenshots](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651/artifacts/15316173766)

## November 30 continuation

- Source d89470465b06ad4bf7a10e5e91198a3643f645e4. Unit 4/4, Android 15 instrumentation 25/25, Lint 0 errors and 5 warnings. In a separate host test, the editor reopened the same saved project after an Android force-stop. [CI run](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46396991541) · [Emulator evidence](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46396991541/artifacts/15369430384)
- A join test exposed negative AAC priming timestamps. The corrected build joined two H.264/AAC fixtures, retained audio and decoded a frame in the second clip. MP4 mute, rotation, hue and vignette were exercised in the same run.
- ARM64 APK 18,638,149 bytes, SHA-256 253bcad6fe0f5941e3f39c2f5bbd45b430ba3ed1c18c79ca32d07da33ffed14b. ZIP integrity, signature v2, manifest and 16 KiB ZIP alignment checked. [ARM64 APK ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46396991541/artifacts/15366182411)

## Typography, drawing and histogram continuation

Source c00eb762c172a894021bdec4172cbb28d67394c7. Android 15 emulator 30/30, unit 4/4, force-stop recovery PASS, Lint 0 errors and 5 warnings. Saved projects reopened with editable text gradient, outline, shadow and text background. Renderer checks cover semi-transparent smoothed strokes and independent vector fill and outline. The histogram test verifies luminance bins and excludes transparent pixels. [CI run](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46399328830) · [Runtime evidence](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46399328830/artifacts/15368847582)

ARM64 debug APK 18,641,173 bytes. SHA-256 ff1ff7d8d3f526501fccfb9d04138d0ce629849e753fa4b5e838169af5dab4ab. The downloaded APK passed v2 signature and 16 KiB ZIP alignment checks. Physical vivo V27 testing remains pending. [ARM64 artifact ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46399328830/artifacts/15368957630)

## Filter and levels continuation

Source 010fe4acb28159be7c413a97f4d49b9ec9d1f378. The Android 15 emulator suite exercised reopened filter stacks, distinct offline preset outputs, batch monochrome conversion, saved preset order and strength, and black/white points. Filter thumbnails and favorites are implemented, with dedicated UI coverage pending. [CI run](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46921927108) · [Runtime evidence](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46921927108/artifacts/15630315072)

ARM64 debug APK 18,662,065 bytes. SHA-256 32b5298f8d2fbf09c8afa1ff7c1d128e2309fd27d15937660c96dba53571314a. [ARM64 artifact ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46921927108/artifacts/15627303169)
