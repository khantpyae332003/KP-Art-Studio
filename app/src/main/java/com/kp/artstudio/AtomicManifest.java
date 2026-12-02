package com.kp.artstudio;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Manifest transactions; all callers in this process share the same lock. */
final class AtomicManifest {
    interface Validator { void validate(byte[] bytes) throws IOException; }

    /** A structurally readable project that must not be silently rolled back. */
    static class RecoveryBlocked extends IOException {
        RecoveryBlocked(String message) { super(message); }
    }

    private final File base, legacy, previous;
    private final long limit;
    private final Validator validator;
    private final StorageBudget budget;

    AtomicManifest(File directory, long limit, Validator validator) {
        this(directory, limit, validator, StorageBudget.DEVICE);
    }

    AtomicManifest(File directory, long limit, Validator validator, StorageBudget budget) {
        this.budget = budget;
        base = new File(directory, "scene.json");
        legacy = new File(directory, "scene.json.bak");
        previous = new File(directory, "scene.json.previous");
        this.limit = limit;
        this.validator = validator;
    }

    static boolean hasManifest(File dir) {
        for (String name : new String[]{"scene.json", "scene.json.bak", "scene.json.previous",
                "scene.json.new", "scene.json.pending", "scene.json.previous.pending"}) {
            if (new File(dir, name).exists()) return true;
        }
        return false;
    }

    byte[] load() throws IOException {
        synchronized (AtomicManifest.class) {
            return recover();
        }
    }

    byte[] inspect() throws IOException {
        synchronized (AtomicManifest.class) {
            return select().bytes;
        }
    }

    void save(byte[] next) throws IOException {
        synchronized (AtomicManifest.class) {
            check(next);
            budget.require(base.getParentFile(), next.length);
            if (hasManifest(base.getParentFile())) {
                byte[] current = recover();
                budget.require(base.getParentFile(), (long) current.length + next.length);
                if (previous.exists()) {
                    try {
                        read(previous);
                    } catch (IOException invalid) {
                        archive(previous);
                    }
                }
                replace(previous, current);
            }
            replace(base, next);
        }
    }

    private static final class Candidate {
        final File file;
        final byte[] bytes;
        Candidate(File file, byte[] bytes) { this.file = file; this.bytes = bytes; }
    }

    private Candidate select() throws IOException {
        IOException failure = new IOException("No valid committed project manifest");
        // On legacy Android AtomicFile, .bak is the authoritative pre-write copy.
        // A .new or .pending is never a committed generation.
        for (File candidate : new File[]{legacy, base, previous}) {
            if (!candidate.exists()) continue;
            final byte[] bytes;
            try {
                bytes = read(candidate);
            } catch (RecoveryBlocked blocked) {
                throw blocked;
            } catch (IOException invalid) {
                failure.addSuppressed(invalid);
                continue;
            }
            return new Candidate(candidate, bytes);
        }
        throw failure;
    }

    private byte[] recover() throws IOException {
        Candidate selected = select();
        if (!selected.file.equals(base)) {
            budget.require(base.getParentFile(), base.length() + selected.bytes.length);
            if (base.exists()) preserveBase(base);
            replace(base, selected.bytes);
        }
        // Retire legacy data only after the committed base exists. Never delete it.
        if (legacy.exists()) archive(legacy);
        return selected.bytes;
    }

    private byte[] read(File source) throws IOException {
        if (!source.isFile() || source.length() > limit) {
            throw new IOException("Invalid manifest file: " + source.getName());
        }
        try (FileInputStream in = new FileInputStream(source);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if ((long) out.size() + count > limit) throw new IOException("Manifest too large");
                out.write(buffer, 0, count);
            }
            byte[] bytes = out.toByteArray();
            check(bytes);
            return bytes;
        }
    }

    private void check(byte[] bytes) throws IOException {
        if (bytes.length > limit) throw new IOException("Manifest too large");
        validator.validate(bytes);
    }

    // Keep the original path intact until the replacement rename succeeds.
    private static void preserveBase(File source) throws IOException {
        File destination = new File(source.getParentFile(),
                source.getName() + ".preserved-" + UUID.randomUUID());
        Files.copy(source.toPath(), destination.toPath());
        try (java.io.RandomAccessFile copy = new java.io.RandomAccessFile(destination, "rw")) {
            copy.getFD().sync();
        }
    }

    private static void archive(File source) throws IOException {
        File destination = new File(source.getParentFile(),
                source.getName() + ".preserved-" + UUID.randomUUID());
        Files.move(source.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE);
    }

    private void replace(File target, byte[] bytes) throws IOException {
        budget.require(target.getParentFile(), bytes.length);
        File pending = new File(target.getParentFile(), target.getName() + ".pending");
        if (pending.exists()) archive(pending);
        Files.createFile(pending.toPath());
        try {
            try (FileOutputStream out = new FileOutputStream(pending)) {
                out.write(bytes);
                out.getFD().sync();
            }
            // Same directory, no non-atomic fallback. A failed move leaves the old target intact.
            Files.move(pending.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException failure) {
            try {
                Files.deleteIfExists(pending.toPath());
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }
}
