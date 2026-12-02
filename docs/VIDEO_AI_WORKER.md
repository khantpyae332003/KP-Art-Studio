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
