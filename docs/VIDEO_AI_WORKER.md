# Video / AI worker batch 1

- VID-001: Explicit clip ordering for the existing compatible-format join flow (2–8 clips). Tap a clip and choose its final position. No drag timeline yet.
- VID-002: Clip-completion progress and cancellation before final muxer stop. This is not percentage or encoding progress.
- AI-001: Revalidate the existing pinned person model before ONNX session creation and check both output channels and every row. Existing Apache-2.0 model provenance and MIT runtime remain documented in MODEL_REGISTRY.md. No new model, engine, dependency, permission or network access.
- QA: Added JVM tests for order and checksum, and an Android test using the existing synthetic MP4 fixture for join progress and cancellation. CI/device verification pending at commit time.

Project Manager: changes limited to video/segmentation and associated resources/tests; coordinate future full timeline and transcoding UI before merge. Existing keyframe trim and compatible-format join restrictions remain. Object segmentation and AI restoration are not implemented by this batch.
