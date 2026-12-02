# QA worker checkpoint (2026-12-03)

Base: `badab7cf7a7f7758f4b05311f78b9fb06636587f`, integration run [121](https://github.com/khantpyae332003/KP-Art-Studio/actions/runs/46400142790) succeeded before this change. That is not evidence for this patch.

- Manifest bytes are bounded by existing MAX_MANIFEST_BYTES and validated via ProjectBundle.validate before save and recovery; referenced asset existence, nonzero size and size cap are checked (not full image decoding).
- Maintain one validated previous manifest, atomic same-directory replacement with file descriptor sync, and a process-wide lock for manifest operations. Invalid legacy or prior manifest files and interrupted staging files are preserved, not automatically deleted.
- Legacy .bak is authoritative only if validated. Uncommitted .new/.pending are never automatically promoted. If all committed copies are invalid, fail closed; preserve files and keep project visible.
- Schema 1 remains unchanged. Newer/unknown schema is not migrated. Missing asset relink, user-facing recovery notification, multi-process locking, power-loss directory durability, quota policy for preservation files, and actual low-space fault injection remain open. Repeated corrupt files consume storage; no automatic deletion policy is introduced.
- Seven JVM regression tests and three Android instrumentation tests added. Execution status must be established by worker CI; no physical device results claimed.
- Production ProjectStore changes need Project Manager and creative/UI worker review before merge (shared persistence contract). No signing, release, version or main changes.
