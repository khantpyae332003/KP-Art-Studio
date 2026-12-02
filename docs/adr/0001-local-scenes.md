# ADR 0001 — keep scenes and source images separate

Accepted for Alpha 02. Keep the Java/Canvas stack and store a versioned manifest alongside app-private originals. This supports non-destructive changes, portable backups and bitmap-free history without requiring the original media URI after import. Use AtomicFile for manifest updates and a serialized worker for storage. A database may support future project indexing. Durable history, migration and reclamation of unused sources require separate changes.
