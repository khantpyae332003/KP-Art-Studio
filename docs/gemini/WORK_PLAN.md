# KP Art Studio — Gemini (Developer #02) Work Plan

- **Repository:** `khantpyae332003/KP-Art-Studio`
- **Integration Base:** `codex/editor-foundation` @ `f18d5bbc513c96e790298790a5080f93ca6ccc70` (CI runs `46245062105` and `46245058594` passed: `apk` + `emulator`)
- **Gemini Branch:** `gemini/creative-tools-foundation`
- **Target PR Base:** `codex/editor-foundation` (while PR #6 remains open and draft)

## Integration Contract (Non-Destructive & Shared Renderer)

1. **Pure Data Contracts:** All creative modules in `com.kp.artstudio.creative.*` operate on `org.json.JSONObject` layer attributes and immutable input `Bitmap`s, never mutating source assets or `Scene` internals directly.
2. **Legacy Compatibility:** All Alpha 01/02 layer keys (`filter`, `filterIntensity`, `brightness`, `contrast`, `saturation`, `exposure`, `temperature`, `tint`, `fade`) and legacy filter IDs (`""`, `mono`, `vivid`, `warm`, `invert`, `cool`, `film`, `sepia`) retain exact neutral defaults and pixel semantics.
3. **Preview/Export Parity:** Spatial effects (sharpness, clarity, vignette, grain, pixelation, chromatic shift, blur, halftone) accept normalized coordinates (`0..1`) or explicit `renderScale` so 384 px proxy previews match full-resolution exports.
4. **History & Undo/Redo:** Slider previews mutate a copied `Scene`; `Apply` commits a single history entry, `Cancel` restores prior state, `Reset` returns parameters to documented neutral values.
5. **Minimal Hot-File Edits:** `SceneRenderer.java` and `MainActivity.java` receive only small, additive adapter hooks; heavy logic and tests live in `com.kp.artstudio.creative.*` and `docs/gemini/`.

## Milestones

- **G0 — Audit & Contract (Done):** Inspected `codex/editor-foundation` (`f18d5bbc`), verified CI green status, branched `gemini/creative-tools-foundation`, documented contract.
- **G1 — Advanced Color & Effects (In Progress):**
  - `ColorAdjustmentSpec`: Data-driven parameter specs (exposure, brightness, contrast, saturation, vibrance, temperature, tint, highlights, shadows, whites, blacks, gamma, fade, vignette, grain, sharpness, clarity, dehaze, hue, split tone, histogram).
  - `ColorMath`: Deterministic pure-Java tone curves, vibrance, 4x5 matrices, seeded grain, vignette, spatial kernels, and 256-bin RGB/Luma histogram.
  - `FilterCatalog`: 8 legacy presets + 28+ distinct original presets across Natural, Cinematic, Warm/Cool, Vintage/Film, Mono, Pastel/Duotone, and Creative Effects, with intensity, categories, and JSON import/export validation.
  - `AndroidColorPipeline`: Safe bitmap-preserving renderer bridge integrated into `SceneRenderer.java` and `MainActivity.java`.
- **G2 — Professional Typography:** Extended text box styling (stroke, shadow, gradient, background pill, letter spacing, local TTF/OTF import with safe validation, Myanmar/Thai/English shaping tests).
- **G3 — Drawing & Masks:** Brush presets (pencil, pen, ink, airbrush, soft/hard eraser), smoothing, color/eyedropper, symmetry, and feathered mask refinement.
- **G4 — Original Stickers, Shapes & Asset Catalog:** License-tracked original vector/SVG-safe assets, categories, search, favorites.
- **G5 — Collage & Editable Templates:** Multi-category editable template catalog with replace/crop/text-edit roundtrips.
- **G6 — Offline CV / Optional AI:** Evaluate compact licensed models with `PersonSegmentation` contract and optional manager.
