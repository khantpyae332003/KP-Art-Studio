package com.kp.artstudio;

import java.io.InterruptedIOException;
import java.util.concurrent.atomic.AtomicInteger;

/** Atomic cancellation boundary: no writes to a document provider before publish wins. */
final class ExportOperation {
    private static final int PREPARING = 0, CANCELLED = 1, PUBLISHING = 2, FINISHED = 3;
    private final AtomicInteger state = new AtomicInteger(PREPARING);

    boolean cancel() { return state.compareAndSet(PREPARING, CANCELLED); }
    boolean isCancelled() { return state.get() == CANCELLED; }

    void check() throws InterruptedIOException {
        if (isCancelled()) throw new InterruptedIOException("Export cancelled");
    }

    void beginPublish() throws InterruptedIOException {
        if (!state.compareAndSet(PREPARING, PUBLISHING)) {
            throw new InterruptedIOException("Export cannot publish");
        }
    }

    void finish() { state.set(FINISHED); }
}
