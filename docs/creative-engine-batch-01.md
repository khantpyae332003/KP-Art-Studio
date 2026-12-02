# Creative engine batch 1 — integration handoff

Base: badab7cf7a7f7758f4b05311f78b9fb06636587f. Scope: ADV-18 RGB curves and ADV-19 levels, **engine only**; do not mark either VERIFIED or full workflow complete.

The existing ColorMath pipeline already includes exposure, highlights, shadows, whites, blacks, gamma, clarity, sharpness, dehaze, hue, vignette, grain, split tone and many filters. Existing PhotoMask, BrushEngine, TypographyEngine, Shapes and TemplateCatalog should be extended rather than duplicated.

Optional image-layer schema-1 fields:
- `levels`: [inputBlack, inputWhite, gamma, outputBlack, outputWhite], e.g. [16, 240, 1.2, 0, 255].
- `rgbCurves`: object with optional `master`, `red`, `green`, `blue` arrays of input/output byte pairs, e.g. [0, 0, 128, 160, 255, 255]. Strictly increasing input coordinates, endpoints 0 and 255, up to 32 points per curve. Piecewise-linear interpolation.

Existing legacy matrix and tone LUT run first; levels, master curve and channel curves follow, then existing stylistic effects. Alpha and fully transparent pixel values are preserved by the new LUT stage. No additional bitmap/full-image allocation. The source bitmap is not mutated by the established AndroidColorPipeline. Optional absent fields leave the old path unchanged; malformed fields fall back to identity independently. Reset removes both keys.

PM/UI coordination: no Scene, SceneRenderer, MainActivity, ProjectBundle or feature matrix modifications in this batch. UI controls, history wiring, project import validation, Android preview/export acceptance and physical ARM64 testing remain pending; coordinate ownership with PM before editing shared files. Use existing JSON layer fields and existing adjustment history rather than adding a parallel scene model. The new fields are additive and bounded by the parser; bundle schema is unchanged.

Tests: ToneMappingTest covers interpolation, levels, channel separation, alpha, JSON roundtrip, composition, invalid input and reset. Pure ToneMapping smoke checks executed locally (javac --release 17, 12 checks passed); repository Gradle/JUnit/Android instrumentation not executed locally.
