# Gemini (Developer #02) — Offline CV & Optional AI Evaluation (G6)

## Existing Baseline Verified on `codex/editor-foundation`
- **Runtime:** ONNX Runtime Mobile (`com.microsoft.onnxruntime:onnxruntime-android:1.22.0`), already declared in `app/build.gradle`.
- **Model:** OpenCV Zoo `PPHumanSeg 2023mar ONNX` (`pphumanseg.onnx`), optional user-imported local file.
  - Exact size: `6,163,938` bytes (~6.16 MB)
  - SHA-256: `552d8a984054e59b5d773d24b9b12022b22046ceb2bbc4c9aaeaceb36a9ddf24`
  - Input tensor: `[1, 3, 192, 192]` float32 (`[-1, 1]` normalized RGB)
  - Output tensor (`save_infer_model/scale_0.tmp_1`): `[1, 2, 192, 192]` float32 (background/foreground logits)
  - Verification: Tested in `EditorTest.installedModelRunsLocalInferenceAndProducesAReopenableMask` on Android 15 x86_64 emulator; physical vivo V27 ARM64 benchmark pending.

## Additional G6 Candidates & Feasibility Assessment (0 THB / Offline-First)
1. **Do NOT add a second inference runtime (LiteRT/NCNN):** `onnxruntime-android:1.22.0` is already in `app/build.gradle` and supports ARM64 (`arm64-v8a`) and x86_64; adding another runtime would bloat APK size without necessity.
2. **Soft-edge / Matting Post-Processing (CPU, zero extra weights):** Feathering/bilateral refinement of the 192x192 binary mask before upscaling to full resolution can be implemented in pure Java/Android without extra model downloads.
3. **Generative Image/Video Models (Stable Diffusion / Diffusion Video):** **BLOCKED** for offline zero-budget mobile APK baseline (weights >1–4 GB, high thermal/RAM pressure on 12 GB device, unacceptable install/download footprint).
