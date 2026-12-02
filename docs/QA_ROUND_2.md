# QA round 2 — recovery and resource review

Baseline [run 46932743110](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46932743110) passed both jobs at 328fef4f69993ed304b939ef45bf58499e146f3f; Android 15 log says 34 tests finished and same project reopened after force-stop. New tests are not verified by that run.

Changes: nonmutating project catalog/thumbnail manifest inspection; no fallback to older generations on missing referenced assets or a newer schema; explicit SAF picker relink of missing/empty/oversized assets with bounded decode and atomic install, preserving invalid original bytes; free-space guard with 1 MiB reserve for manifest transactions, imports, duplicate copies and bundle extraction; immutable queued autosave snapshots and disposal of newly decoded images on failed load or abandoned open; 100 undo plus 100 redo snapshot test. Existing MAX_MANIFEST_BYTES and ProjectBundle.validate preserved.

Four JVM recovery regressions, four Android recovery regressions and one JVM history stress regression added. Low-space tests inject available-space values rather than fill disk. No physical device result claimed. UI worker must review shared MainActivity changes before merge.

Schema 1 is the only documented published version; do not invent schema 0 conversion. Newer formats are retained and rejected; actual migration awaits an old-format fixture and agreed schema. Explicit relink now also detects nonempty but undecodable images and preserves the old bytes. The chooser currently shows asset IDs, not layer names. Missing-asset picker UI and activity recreation need instrumented end-to-end verification. Quota is a free-space reserve, not a hard per-project cap; no automatic deletion. Multi-process locking, directory fsync/power loss, system quota failure injection, native ARM64 device runtime, compatible upgrade, memory profiling and final release signature remain open.

UI worker [run 46932563545](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46932563545) failed compilation in RecentProjectCard.java:34: cannot find symbol class StudioIcon. MainActivity baseline defines StudioIcon as nested; inspect visibility and provide shared package-level drawable or accessible qualified reference without duplicating definitions. No other worker branches modified.

Baseline manifest declares no uses-permission; only launcher MainActivity exported. ONNX Runtime Android 1.22.0 MIT and GPL-3.0 notices documented; dependency provenance needs final independent review. Existing CI checks ZIP integrity, 16 KiB ZIP alignment, APK badging, signature and SHA256SUMS for universal and ARM64; native ELF LOAD alignment independent verification still required for this commit. No final release or signing changes.

Native release gate: add a stdlib ELF64 PT_LOAD verifier for arm64-v8a and x86_64, with six synthetic unit tests; APK ZIP alignment is still independently checked. Actual new CI evidence is required.
