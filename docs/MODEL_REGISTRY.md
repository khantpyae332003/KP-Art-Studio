# Model registry

| Field | PPHumanSeg 2023mar |
|---|---|
| Purpose | Person foreground segmentation on an editable photo layer |
| Model | FP32 ONNX, 6,163,938 bytes |
| SHA-256 | 552d8a984054e59b5d773d24b9b12022b22046ceb2bbc4c9aaeaceb36a9ddf24 |
| Weights and conversion sources | PaddleHub model port in OpenCV Zoo. The model directory declares Apache-2.0 for its files. |
| Runtime | ONNX Runtime Android 1.22.0 (MIT), CPU, two intra-op threads |
| Inputs | RGB FP32 NCHW, 1 × 3 × 192 × 192, normalized to [-1, 1] |
| Outputs | Two class scores, converted to editable PNG alpha asset |
| Installation | Explicit local file import. SHA-256 and file length must match. Remove from the person cutout menu. |
| Test | Android 15 x86_64 in airplane mode. The astronaut fixture produced 14,833 foreground pixels and persisted a transparent PNG mask. One session-load-plus-inference observation was 138 ms. |
| Outstanding | Physical ARM64 timing and memory, representative portrait edge quality, other segmentation classes and restoration |

The model is optional. The app does not download models and exports already-generated masks without running inference again. The current person and color-key cutout tools share one generated-mask slot. Manual cutout uses separately editable strokes.

- [OpenCV Zoo model, license and upstream provenance](https://github.com/opencv/opencv_zoo/tree/main/models/human_segmentation_pphumanseg)
- [Exact ONNX file](https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/human_segmentation_pphumanseg/human_segmentation_pphumanseg_2023mar.onnx)
- [Android 15 inference evidence](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46243988596/artifacts/15303561319)
