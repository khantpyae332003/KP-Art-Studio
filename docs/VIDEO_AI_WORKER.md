# Video / AI worker batch 1

- VID-001: Explicit clip ordering for the existing compatible-format join flow (2–8 clips). Tap a clip and choose its final position. No drag timeline yet.
- VID-002: Clip-completion progress and cancellation before final muxer stop. This is not percentage or encoding progress.
- AI-001: Revalidate the existing pinned person model before ONNX session creation and check both output channels and every row. Existing Apache-2.0 model provenance and MIT runtime remain documented in MODEL_REGISTRY.md. No new model, engine, dependency, permission or network access.
- QA: Added JVM tests for order and checksum, and an Android test using the existing synthetic MP4 fixture for join progress and cancellation. CI/device verification pending at commit time.

Project Manager: changes limited to video/segmentation and associated resources/tests; coordinate future full timeline and transcoding UI before merge. Existing keyframe trim and compatible-format join restrictions remain. Object segmentation and AI restoration are not implemented by this batch.

## Batches 2–3

- VID-004–010: persisted eight-clip non-destructive timeline via VideoActivity, with explicit save trim, split, move/remove, single-clip preview and staged MP4 export. Matching H.264/AAC, next-sync cuts, global mute/rotation; no transcoding, cross-clip preview or exact frame cuts. URI read grants required. Temporary intermediates consume storage; not benchmarked.
- AI-003: existing person model input/output signature checked; install and inference serialized. No change to model provenance or checksum.
- IMG-001–003: Quick Tools exposes deterministic contrast stretch, median denoise and bilinear 2x upscale, bounded to 2048 output edge. Not AI super-resolution or learned denoising; no new dependencies or permissions. Source remains untouched. Processing is per image and row buffers are bounded. Physical ARM64 heap/latency not measured.
- QA: timeline model, timeline MP4 export, pixel math and synthetic bitmap tests added. Android CI pending at commit time. No new model weights or license obligations.

## V5 batch 4

Pinned baseline 49ba5a93b05b0607cf42c216f965f90fcbde0b0d: [worker CI success](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46933466093). Combined 261cd09347c3605e217ce05adcbd8f6a276a1d42 [CI failure](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46933642216): checkDebugAarMetadata cannot resolve ONNX Android 1.22.0 from Google/Maven Central; identical Gradle settings and dependency in worker and integration; integration emulator passed. PM should retry failed APK job and investigate repository availability/cache before changing dependency; no worker source fix evidenced for that failure.

Original inventory IDs VID-02, VID-03, VID-05, VID-06, VID-09, VID-24, VID-25: timeline gets duplicate, independent playhead, sequential clip playback (not gapless; uses VideoView), corruption write lock. Schema v1 unchanged. Clip bounds are source milliseconds, exclusive end; next returns -1 after final clip. UI calls on main thread; preview stops at edit/picker/lifecycle boundary. No new dependency or permission. Export remains sync-frame remux with global mute/rotation and matching formats. No new integrated or device verification. Tests: TimelinePlaybackTest covers duplicate, persistence, sequence boundaries, clamp and cap. Android workflow not run at commit time. Reference sources checked Dec 3 2026: official mobile app page describes music, text, filters, effects and collages; exact Android version/entitlements unknown. AI hub and web editor are separate web sources, not evidence of offline Android availability. Help center lists background removal/enhance guides. No denominator changes.

## V5 batch 5

VID-02: explicit source relink per selected clip; validates new URI duration and persistable grant before mutation; original clip remains when rejected, only selected clip changes even for duplicated sources. Background metadata lookup; main-thread timeline mutation; schema v1 unchanged. Existing selected range preserved; no automatic claim that replacement is the same media. Tests: TimelineRelinkTest. Android picker/device tests pending. Batch 4 local Java 17-targeted harness: 13 assertions passed on JDK 21 with matching blob SHAs for VideoTimeline and ClipOrder; no JUnit or Android execution claimed for the new commit.

## V5 batch 6
VID-02/05/06: session undo/redo for timeline import, trim, split, move, remove, duplicate and relink. Main-thread snapshots use existing schema v1, 32 entries per stack, no media copies, redo invalidated on new edits. Restored timeline is persisted through existing preferences; history itself is not persisted. Selected clip cleared on restore. No change to export engine or shared project schema. TimelineHistoryTest exercises branching and 100 edits with bounded history. Android UI/CI pending.
