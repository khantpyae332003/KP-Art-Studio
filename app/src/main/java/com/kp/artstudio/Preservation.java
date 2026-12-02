package com.kp.artstudio;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Bound exceptional recovery archives without ever pruning user data. */
final class Preservation {
    static final int MAX_FILES = 32;
    static final class LimitReached extends AtomicManifest.RecoveryBlocked {
        LimitReached() { super("Recovery archive limit reached; existing data retained"); }
    }

    private static File[] existing(File source) throws IOException {
        File[] files = source.getParentFile().listFiles((d, n) -> n.contains(".preserved-"));
        if (files == null) throw new IOException("Cannot inspect recovery archive");
        return files;
    }

    private static File destination(File source, File[] old) throws IOException {
        if (old.length >= MAX_FILES) throw new LimitReached();
        return new File(source.getParentFile(), source.getName() + ".preserved-" + UUID.randomUUID());
    }

    static void archive(File source) throws IOException {
        Files.move(source.toPath(), destination(source, existing(source)).toPath(),
                StandardCopyOption.ATOMIC_MOVE);
    }

    static void copy(File source, StorageBudget budget) throws IOException {
        if (!source.isFile()) throw new IOException("Cannot preserve non-file");
        File[] old = existing(source);
        for (File file : old) {
            if (file.isFile() && file.getName().startsWith(source.getName() + ".preserved-")
                    && sameBytes(source, file)) return;
        }
        File target = destination(source, old);
        budget.require(source.getParentFile(), source.length());
        File temporary = new File(source.getParentFile(), ".preserve-copy-" + UUID.randomUUID());
        try {
            Files.copy(source.toPath(), temporary.toPath());
            try (RandomAccessFile out = new RandomAccessFile(temporary, "rw")) {
                out.getFD().sync();
            }
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary.toPath());
        }
    }

    private static boolean sameBytes(File a, File b) throws IOException {
        if (a.length() != b.length()) return false;
        try (InputStream left = new BufferedInputStream(new FileInputStream(a));
             InputStream right = new BufferedInputStream(new FileInputStream(b))) {
            int value;
            while ((value = left.read()) != -1) if (value != right.read()) return false;
            return right.read() == -1;
        }
    }
}
