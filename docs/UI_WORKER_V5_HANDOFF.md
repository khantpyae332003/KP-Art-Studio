# UI worker V5 handoff — visual tool previews

Base worker checkpoint: 2fa1e7ae59aafd5c4cfcbf204b7c0529a36175ed. Independent APK/emulator run 46933589181 passed; do not transfer that result to this batch or integration. Combined run 46933642216 APK failed at checkDebugAarMetadata resolving ONNX Runtime 1.22.0; emulator passed. Dependency ownership stays with PM/Video+AI.

## Shared MainActivity contract
- fontOptions(boolean styles): UI thread only; existing text-layer ID is checked before applying. Android system family identifiers (sans-serif, serif, monospace) and integer Typeface styles 0–3 use existing fontFamily/fontStyle fields/defaults. Selection calls change() once; cancel does not modify the scene. No schema changes or custom fonts.
- StudioToolPreview.fontRow(Context,String,String,String,int,boolean): actual selected text, system shaping, visual selected state; display only, not export. TextView may ellipsize to two lines; no truncation of saved text.
- StudioToolPreview.brush(String): 96×48 ARGB synthetic scene with normalized points, fixed sample color/size; existing SceneRenderer.draw on UI thread, six bounded previews per opening. No new model or renderer fields. Actual strokes keep existing canvas.strokeLayer contract; sample is not added to history. Export unaffected.
- Tests: StudioToolPreviewTest verifies rendered stroke alpha/difference, all six previews, mixed-script sample and bold style. New CI not yet observed; physical and full open/edit/undo/redo/save/reopen/export acceptance remain NOT_RUN.
- Relevant IDs: TYPE-01, TYPE-04, TYPE-05, DRAW-01/02/03/04/09, TXT-03/04/05. Existing inventory statuses unchanged pending integrated evidence. PM-01 and FX-01 have independent source evidence; integrated acceptance still pending.
- Remaining: TYPE-02/12/14/15/17/18/19, FX-03/04/05/06, DRAW-05–08/10–13/15–19/21–26/31/34/35, STU-02/03/05/06/08/13–24/26–32, QA-01–06, EX-01/02/06–09 and shared creative-engine controls, subject to inventory reconciliation.

## Batch 2 — FX-01 and FX-05
- FilterFavorites(SharedPreferences), contains(String), toggle(String): local preference set, UI-thread writes; ID is existing catalog stable ID (including empty Normal). No scene schema, network, undo or export changes. Filter choice still commits existing filter field and clears intensity through change(). Favorite toggles are not edits. Scope controls and empty state are localized in en/my/th.
- Thumbnail generation uses existing single-thread executor with a volatile generation counter invalidated in closePanel(). 96px ARGB preview per preset using presetPreview; no new render contract. UI callbacks discard stale images. Preview failure retains icon and does not claim success.
- FilterFavoritesTest covers independent IDs, normal ID, reload, removal. Full picker interaction, save/export parity and three-locale screenshots not run. FX-05 source workflow implemented; no verified status claimed. FX-01 async improvement, no integrated evidence yet.

## Batch 3 — EX-03 / OUT-01 / OUT-02 composition preview
- ExportPreview.dimensions(int,int) accepts 1..MAX_EDGE, bounds longer side to 320px, rounds other side to >=1. ExportPreview.render(File,Scene,boolean,int,int) uses existing SceneRenderer.render, reads saved assets only; returns caller-owned bitmap or throws. No schema, export transaction, or engine changes.
- MainActivity export dialog snapshots scene on UI thread; preview render runs on existing thumbnail executor, debounces dimension edits by 180ms, uses generation cancellation and recycles stale/dismissed images. JPEG uses white background, PNG/WebP transparent checkerboard. Preview reflects composition/aspect, not encoding quality. Actual export unchanged. Dismissal cancels preview delivery, not an in-progress final export.
- ExportPreviewTest adds dimension and alpha/opaque regression coverage. NOT_RUN on new commit until CI. Full export cancellation (EX-06) and final destination cleanup (EX-09) remain separate PM/QA work.

## Batch 4 — STU-10 / STU-25 / STU-27 gallery responsiveness
- visualGallery callbacks still use original catalog indices. Template and sticker previews use existing SceneRenderer through a bounded thumbnail executor, never mutate the current scene. Preview callback must return a newly allocated bitmap, owned by the dialog; dismiss clears views and recycles delivered images, discards pending results. Selection remains existing commit/install path. No scene schema changes.
- GallerySearch.matches uses Unicode NFC and Locale.ROOT case folding without stripping marks. Adds localized no-results state and IME resize. GallerySearchTest covers English, canonical composition, Burmese and Thai. NOT_RUN in Android CI; no claim of integrated acceptance.

## Batch 5 — TYPE-18 editable typography presets
- TypographyPresets.apply(JSONObject,int) supports existing text layers, indices 0–3. Writes only existing style keys, resets gradient/background style fields, preserves text, ID, geometry, size, rotation and opacity. UI checks selected ID and applies one existing change() transaction; cancel is non-mutating. No schema changes. Preview uses actual SceneRenderer on a 320×160 sample, not a promise of identical layout for differently sized user boxes. No custom-font import.
- TypographyPresetsTest checks style round trip, geometry/content preservation and rendered preview difference; Android execution NOT_RUN. Full undo/redo/save/export acceptance remains pending. TYPE-18 source-implemented only.

## Batch 6 — EX-06 staged export cancellation
- ExportOperation is a thread-safe atomic state boundary. User can cancel before publishing, including during rendering/encoding (cooperative between phases, not interrupting native calls). Once publish wins, cancellation is disabled; never intentionally interrupt an SAF write. UI displays localized render/encode/write/cancel stages. Existing renderer and MIME/quality behavior preserved. Temp files cleaned in finally. Failed or cancelled exports never update share URI or report success. Existing source/project files unchanged.
- SAF provider may create empty file before export or leave partial data after an I/O failure. Do not blindly delete a potentially pre-existing user document. Explicit warning; EX-09 provider cleanup remains partial. Lifecycle interruption and physical provider acceptance pending. ExportOperationTest covers cancel, publish, and 100 races. Android CI NOT_RUN until observed.

## Batch 7 — DRAW-21 canvas eyedropper
- StudioColorPicker adds an optional neutral action, preserving existing overload. CanvasColorSampler uses ExportPreview at <=320px, normalized 0..1000 coordinate sliders and touch target. Fully transparent pixels rejected; nonzero alpha samples are converted to opaque RGB because the existing picker contract is RGB. Sampling is approximate due to downsampled preview, not exact full-resolution source pixels. Confirm calls existing color callback exactly once; cancel changes no scene. Async render and dismiss cleanup; no schema changes. Android pixel test added, NOT_RUN. DRAW-21 source workflow, integrated acceptance pending.
