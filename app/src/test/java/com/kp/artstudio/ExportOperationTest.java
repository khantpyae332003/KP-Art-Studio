package com.kp.artstudio;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.InterruptedIOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ExportOperationTest {
    @Test public void cancellationPreventsPublishing() throws Exception {
        ExportOperation op = new ExportOperation();
        assertTrue(op.cancel());
        assertTrue(op.isCancelled());
        try { op.check(); fail("check should cancel"); } catch (InterruptedIOException expected) {}
        try { op.beginPublish(); fail("publish after cancellation"); } catch (InterruptedIOException expected) {}
    }
    @Test public void publishingCannotBeInterruptedByCancellation() throws Exception {
        ExportOperation op = new ExportOperation();
        op.beginPublish();
        assertFalse(op.cancel());
        op.check();
        op.finish();
        assertFalse(op.cancel());
    }
    @Test public void cancelAndPublishAreMutuallyExclusive() throws Exception {
        for (int i = 0; i < 100; i++) {
            ExportOperation op = new ExportOperation();
            CountDownLatch start = new CountDownLatch(1);
            AtomicBoolean cancelled = new AtomicBoolean();
            Thread thread = new Thread(() -> {
                try { start.await(); cancelled.set(op.cancel()); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            thread.start();
            start.countDown();
            boolean published = false;
            try { op.beginPublish(); published = true; } catch (InterruptedIOException expected) {}
            thread.join(2000);
            assertFalse(thread.isAlive());
            assertTrue(published ^ cancelled.get());
        }
    }
}
