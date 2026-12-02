package com.kp.artstudio;

import java.io.File;
import java.io.IOException;

/** Conservative free-space gate; actual writes still handle I/O failures. */
final class StorageBudget {
    static final long RESERVE_BYTES = 1024L * 1024;
    interface Available { long bytes(File directory); }
    static final StorageBudget DEVICE = new StorageBudget(File::getUsableSpace);
    private final Available available;
    StorageBudget(Available available) { this.available = available; }

    void require(File directory, long bytes) throws IOException {
        if (!directory.isDirectory() || bytes < 0) throw new IOException("Invalid storage target");
        long free = available.bytes(directory);
        if (free < RESERVE_BYTES || bytes > free - RESERVE_BYTES) {
            throw new InsufficientSpaceException();
        }
    }

    static final class InsufficientSpaceException extends IOException {
        InsufficientSpaceException() { super("Insufficient project storage; existing files retained"); }
    }
}
