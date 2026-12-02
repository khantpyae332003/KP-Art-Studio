package com.kp.artstudio;

import static org.junit.Assert.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class AtomicManifestTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static String text(byte[] b) { return new String(b, StandardCharsets.UTF_8); }
    private AtomicManifest store(File dir) {
        return new AtomicManifest(dir, 32, b -> {
            if (!text(b).startsWith("valid:")) throw new IOException("Invalid");
        });
    }
    private void put(File dir, String name, String value) throws IOException {
        Files.write(new File(dir, name).toPath(), bytes(value));
    }
    private String get(File dir, String name) throws IOException {
        return text(Files.readAllBytes(new File(dir, name).toPath()));
    }
    private boolean preserved(File dir, String prefix, String content) throws IOException {
        File[] files = dir.listFiles((d, n) -> n.startsWith(prefix + ".preserved-"));
        assertNotNull(files);
        for (File f : files) if (content.equals(text(Files.readAllBytes(f.toPath())))) return true;
        return false;
    }
    @Test public void rejectsInvalidAndOversizeWithoutReplacingGoodBackup() throws Exception {
        File dir = folder.newFolder();
        AtomicManifest m = store(dir);
        m.save(bytes("valid:first"));
        m.save(bytes("valid:second"));
        assertThrows(IOException.class, () -> m.save(bytes("invalid")));
        assertThrows(IOException.class, () -> m.save(new byte[33]));
        assertEquals("valid:second", text(m.load()));
        assertEquals("valid:first", get(dir, "scene.json.previous"));
    }
    @Test public void restoresPreviousAndPreservesCorruptBase() throws Exception {
        File dir = folder.newFolder();
        AtomicManifest m = store(dir);
        m.save(bytes("valid:first"));
        m.save(bytes("valid:second"));
        put(dir, "scene.json", "broken");
        assertEquals("valid:first", text(m.load()));
        assertEquals("valid:first", get(dir, "scene.json"));
        assertEquals("valid:first", get(dir, "scene.json.previous"));
        assertTrue(preserved(dir, "scene.json", "broken"));
    }
    @Test public void legacyBackupWinsOnlyWhenValid() throws Exception {
        File dir = folder.newFolder();
        put(dir, "scene.json", "valid:interrupted");
        put(dir, "scene.json.bak", "valid:legacy");
        assertEquals("valid:legacy", text(store(dir).load()));
        assertTrue(preserved(dir, "scene.json", "valid:interrupted"));
        put(dir, "scene.json.bak", "invalid");
        assertEquals("valid:legacy", text(store(dir).load()));
        assertTrue(preserved(dir, "scene.json.bak", "invalid"));
        assertFalse(new File(dir, "scene.json.bak").exists());
    }
    @Test public void interruptedWritesNeverReplaceCommittedData() throws Exception {
        File dir = folder.newFolder();
        AtomicManifest m = store(dir);
        m.save(bytes("valid:committed"));
        put(dir, "scene.json.new", "valid:uncommitted");
        put(dir, "scene.json.pending", "partial");
        assertEquals("valid:committed", text(m.load()));
        m.save(bytes("valid:next"));
        assertTrue(preserved(dir, "scene.json.pending", "partial"));
        assertEquals("valid:next", text(m.load()));
        assertEquals("valid:uncommitted", get(dir, "scene.json.new"));
    }
    @Test public void allCorruptOrUncommittedFailsClosed() throws Exception {
        File dir = folder.newFolder();
        put(dir, "scene.json", "broken");
        put(dir, "scene.json.bak", "also broken");
        put(dir, "scene.json.new", "valid:uncommitted");
        assertThrows(IOException.class, () -> store(dir).load());
        assertThrows(IOException.class, () -> store(dir).save(bytes("valid:new")));
        assertEquals("broken", get(dir, "scene.json"));
        assertEquals("also broken", get(dir, "scene.json.bak"));
        assertTrue(AtomicManifest.hasManifest(dir));
    }
    @Test public void serializesConcurrentSavesAcrossInstances() throws Exception {
        File dir = folder.newFolder();
        store(dir).save(bytes("valid:initial"));
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                final int n = i;
                futures.add(executor.submit(() -> { store(dir).save(bytes("valid:" + n)); return null; }));
            }
            for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
            String current = text(store(dir).load());
            String backup = get(dir, "scene.json.previous");
            assertTrue(current.matches("valid:[0-9]+"));
            assertTrue(backup.matches("valid:[0-9]+"));
            assertNotEquals(current, backup);
        } finally {
            executor.shutdownNow();
        }
    }
    @Test public void corruptPreviousIsPreservedBeforeReplacement() throws Exception {
        File dir = folder.newFolder();
        AtomicManifest m = store(dir);
        m.save(bytes("valid:first"));
        put(dir, "scene.json.previous", "corrupt");
        m.save(bytes("valid:second"));
        assertTrue(preserved(dir, "scene.json.previous", "corrupt"));
        assertEquals("valid:first", get(dir, "scene.json.previous"));
    }
    @Test public void lowStorageDoesNotTouchCommittedGenerations() throws Exception {
        File dir = folder.newFolder();
        AtomicManifest healthy = store(dir);
        healthy.save(bytes("valid:first"));
        healthy.save(bytes("valid:second"));
        AtomicManifest low = new AtomicManifest(dir, 32, b -> {}, new StorageBudget(d -> 0));
        assertThrows(StorageBudget.InsufficientSpaceException.class, () -> low.save(bytes("valid:third")));
        assertEquals("valid:second", get(dir, "scene.json"));
        assertEquals("valid:first", get(dir, "scene.json.previous"));
    }
    @Test public void readOnlyInspectionNeverRepairsCorruptBase() throws Exception {
        File dir = folder.newFolder();
        AtomicManifest m = store(dir);
        m.save(bytes("valid:first"));
        m.save(bytes("valid:second"));
        put(dir, "scene.json", "broken");
        assertEquals("valid:first", text(m.inspect()));
        assertEquals("broken", get(dir, "scene.json"));
        assertFalse(preserved(dir, "scene.json", "broken"));
    }
    @Test public void unsupportedOrIncompleteCurrentNeverSilentlyRollsBack() throws Exception {
        File dir = folder.newFolder();
        put(dir, "scene.json", "blocked");
        put(dir, "scene.json.previous", "valid:old");
        AtomicManifest m = new AtomicManifest(dir, 32, b -> {
            if (text(b).equals("blocked")) throw new AtomicManifest.RecoveryBlocked("Blocked");
        });
        assertThrows(AtomicManifest.RecoveryBlocked.class, m::load);
        assertEquals("blocked", get(dir, "scene.json"));
        assertEquals("valid:old", get(dir, "scene.json.previous"));
    }
    @Test public void lowStorageDuringRecoveryRetainsCorruptAndBackup() throws Exception {
        File dir = folder.newFolder();
        put(dir, "scene.json", "broken");
        put(dir, "scene.json.previous", "valid:old");
        AtomicManifest low = new AtomicManifest(dir, 32, b -> {
            if (!text(b).startsWith("valid:")) throw new IOException("Invalid");
        }, new StorageBudget(d -> 0));
        assertThrows(StorageBudget.InsufficientSpaceException.class, low::load);
        assertEquals("broken", get(dir, "scene.json"));
        assertEquals("valid:old", get(dir, "scene.json.previous"));
    }
    @Test public void nonFileManifestNeverTriggersRollback() throws Exception {
        File dir = folder.newFolder();
        assertTrue(new File(dir, "scene.json").mkdir());
        put(dir, "scene.json.previous", "valid:old");
        assertThrows(AtomicManifest.RecoveryBlocked.class, () -> store(dir).load());
        assertTrue(new File(dir, "scene.json").isDirectory());
        assertEquals("valid:old", get(dir, "scene.json.previous"));
    }
    @Test public void repeatedPreservationDoesNotDuplicateIdenticalBytes() throws Exception {
        File dir = folder.newFolder();
        put(dir, "scene.json", "broken");
        File base = new File(dir, "scene.json");
        Preservation.copy(base, StorageBudget.DEVICE);
        Preservation.copy(base, StorageBudget.DEVICE);
        assertEquals(1, dir.listFiles((d,n) -> n.startsWith("scene.json.preserved-")).length);
        assertEquals("broken", get(dir, "scene.json"));
    }
    @Test public void preservationLimitFailsClosedWithoutDeletingOldData() throws Exception {
        File dir = folder.newFolder();
        put(dir, "scene.json", "broken");
        put(dir, "scene.json.previous", "valid:old");
        for (int i = 0; i < Preservation.MAX_FILES; i++) put(dir, "scene.json.preserved-" + i, "old:" + i);
        assertThrows(Preservation.LimitReached.class, () -> store(dir).load());
        assertEquals("broken", get(dir, "scene.json"));
        assertEquals("valid:old", get(dir, "scene.json.previous"));
        assertEquals(Preservation.MAX_FILES, dir.listFiles((d,n) -> n.startsWith("scene.json.preserved-")).length);
    }
}
