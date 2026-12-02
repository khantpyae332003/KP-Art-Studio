# Execution checkpoint

- Repository: [khantpyae332003/KP-Art-Studio](https://github.com/khantpyae332003/KP-Art-Studio).
- Branch: codex/editor-foundation. [Draft PR #6](https://github.com/khantpyae332003/KP-Art-Studio/pull/6). Main has the preserved Alpha 01 checkpoint.
- Recorded in UTC on 2026-11-29. The APK source commit is 7d3f39018d630afcdebadb3685b3d5a78c7b8621 and was pushed to the branch. This documentation follows that source checkpoint.
- Latest tested build: [Run 46240310876 — PASS](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240310876). [Debug APK artifact ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46240310876/artifacts/15301283906).
- Gate: Alpha 02 editor foundation with an initial photo-tool slice, including non-destructive brush cutout. The parity matrix and test report record the exact scope.
- Prior green cutout checkpoint: [Run 46239955496](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46239955496).
- Earlier diagnostic failures: [first foundation CI](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46239345469) and [bundle CI](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46239586490) reached instrumentation, then Gradle uninstalled the APK before the screenshot step. Subsequent CI reinstalls the APK for launch evidence.
- Unresolved dependencies: physical Android device and authorized release signing. Gradle and Android CI can proceed without either.
- Next task: add a process-death recovery test and bounded crop/transform acceptance fixtures. Then implement free crop and transform handles without changing preview/export geometry.

    git fetch origin codex/editor-foundation
    git switch codex/editor-foundation
    git status --short
    ./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
    ./gradlew --no-daemon :app:connectedDebugAndroidTest

## Alpha 03 checkpoint

Verified APK source is 7235e12d97651293d1db09ee9fde0ef2b2038859. The feature inventory now covers the editor, design, optional person cutout, quick tools and single-clip video workflows. This is an ongoing development branch.

- [Passing build and test run](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651)
- [ARM64 APK ZIP](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46277091651/artifacts/15317065626)
- Next work includes explicit video rotation and multi-clip assembly, edit recovery after process death and advanced photo restoration.

## November 30 continuation

APK and test source d89470465b06ad4bf7a10e5e91198a3643f645e4. Added muted and rotated MP4 export, compatible clip joins, hue and vignette. Force-stop recovery of a saved project passed. Next unresolved areas include project write-interruption recovery, a multi-clip timeline, transitions and full audio mixing. [CI](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46396991541)

## Typography and drawing continuation

Latest APK source c00eb762c172a894021bdec4172cbb28d67394c7. Adds text outline, configurable shadow, background, gradient, canvas histogram, brush opacity, stroke smoothing, vector line and shape outline. The branch remains on a debug checkpoint while the feature matrix tracks the remaining requirements. [Passing run and artifacts](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46399328830)

## December 2 filter and levels continuation

Latest APK source 010fe4acb28159be7c413a97f4d49b9ec9d1f378. Adds editable stack, new offline grades, favorites and previews, reusable presets, batch presets and input levels. The fixed scope remains 364 rows. [Passing build](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46921927108)
