package com.kp.artstudio;

import static org.junit.Assert.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@RunWith(AndroidJUnit4.class)
public class ProjectRecoveryTest {
    private ProjectStore store() {
        return new ProjectStore(new File(InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getCacheDir(), "recovery-" + java.util.UUID.randomUUID()));
    }
    @Test public void invalidSchemaCannotReplaceGoodScene() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("First", 10, 10));
        store.save(dir, Scene.create("Second", 10, 10));
        Scene bad = Scene.create("Invalid", 10, 10);
        Scene.put(bad.data, "schema", 999);
        assertThrows(IOException.class, () -> store.save(dir, bad));
        assertEquals("Second", store.load(dir).data.optString("title"));
        assertTrue(new File(dir, "scene.json.previous").isFile());
    }
    @Test public void missingAssetCannotReplaceGoodScene() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Safe", 10, 10));
        Scene bad = Scene.create("Missing", 10, 10);
        bad.layers().put(Scene.layer("image", "Lost", 0, 0, 10, 10));
        Scene.put(bad.layer(0), "asset", java.util.UUID.randomUUID() + ".image");
        assertThrows(IOException.class, () -> store.save(dir, bad));
        assertEquals("Safe", store.load(dir).data.optString("title"));
    }
    @Test public void damagedManifestRestoresValidatedPreviousScene() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Previous", 10, 10));
        store.save(dir, Scene.create("Latest", 10, 10));
        Files.write(new File(dir, "scene.json").toPath(), "{".getBytes(StandardCharsets.UTF_8));
        assertEquals("Previous", store.load(dir).data.optString("title"));
        assertEquals("Previous", store.load(dir).data.optString("title"));
        assertEquals(1, dir.listFiles((d,n) -> n.startsWith("scene.json.preserved-")).length);
    }
    private byte[] png() {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(10, 10, android.graphics.Bitmap.Config.ARGB_8888);
        try {
            b.eraseColor(android.graphics.Color.BLUE);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            assertTrue(b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out));
            return out.toByteArray();
        } finally { b.recycle(); }
    }
    @Test public void missingAssetRelinkPreservesLatestSceneAndRejectsBadInput() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Old", 10, 10));
        File image = store.importAsset(dir, new java.io.ByteArrayInputStream(png()));
        Scene latest = Scene.create("Latest", 10, 10);
        latest.layers().put(Scene.layer("image", "Photo", 0, 0, 10, 10));
        Scene.put(latest.layer(0), "asset", image.getName());
        store.save(dir, latest);
        // Simulated loss in an isolated test fixture only.
        assertTrue(image.delete());
        assertThrows(ProjectStore.MissingAssetsException.class, () -> store.load(dir));
        assertEquals("Latest", store.inspect(dir).data.optString("title"));
        assertEquals(java.util.Collections.singletonList(image.getName()), store.missingAssets(dir));
        try {
            store.repairAsset(dir, image.getName(), new java.io.ByteArrayInputStream(new byte[]{1,2,3}));
            fail("Corrupt replacement accepted");
        } catch (IOException | RuntimeException expected) { assertFalse(image.exists()); }
        store.repairAsset(dir, image.getName(), new java.io.ByteArrayInputStream(png()));
        Scene recovered = store.load(dir);
        assertEquals("Latest", recovered.data.optString("title"));
        assertEquals(latest.layer(0).optString("id"), recovered.layer(0).optString("id"));
        assertTrue(store.missingAssets(dir).isEmpty());
        assertThrows(IOException.class, () -> store.repairAsset(dir, image.getName(), new java.io.ByteArrayInputStream(png())));
        android.graphics.Bitmap rendered = SceneRenderer.render(dir, recovered, false);
        try { assertEquals(android.graphics.Color.BLUE, rendered.getPixel(5, 5)); }
        finally { rendered.recycle(); }
    }
    @Test public void newerSchemaIsPreservedInsteadOfRollback() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Old", 10, 10));
        store.save(dir, Scene.create("Latest", 10, 10));
        Scene newer = Scene.create("Future", 10, 10);
        Scene.put(newer.data, "schema", 2);
        byte[] bytes = newer.data.toString().getBytes(StandardCharsets.UTF_8);
        File base = new File(dir, "scene.json");
        Files.write(base.toPath(), bytes);
        assertThrows(ProjectStore.UnsupportedSchemaException.class, () -> store.load(dir));
        assertArrayEquals(bytes, Files.readAllBytes(base.toPath()));
    }
    @Test public void quotaRejectionDuringAssetImportKeepsExistingProject() throws Exception {
        File root = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "quota-" + java.util.UUID.randomUUID());
        ProjectStore normal = new ProjectStore(root);
        File dir = normal.create();
        normal.save(dir, Scene.create("Safe", 10, 10));
        ProjectStore low = new ProjectStore(root, new StorageBudget(d -> 0));
        assertThrows(StorageBudget.InsufficientSpaceException.class,
                () -> low.importAsset(dir, new java.io.ByteArrayInputStream(png())));
        assertEquals("Safe", normal.load(dir).data.optString("title"));
    }
    @Test public void corruptNonemptyImageCanBeRelinkedWithoutDiscardingOriginal() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        File image = store.importAsset(dir, new java.io.ByteArrayInputStream(png()));
        Scene scene = Scene.create("Repair corrupt", 10, 10);
        scene.layers().put(Scene.layer("image", "Photo", 0, 0, 10, 10));
        Scene.put(scene.layer(0), "asset", image.getName());
        store.save(dir, scene);
        byte[] damaged = new byte[]{1, 2, 3, 4};
        Files.write(image.toPath(), damaged);
        assertEquals(java.util.Collections.singletonList(image.getName()), store.missingAssets(dir));
        store.repairAsset(dir, image.getName(), new java.io.ByteArrayInputStream(png()));
        File[] preserved = dir.listFiles((d, n) -> n.startsWith(image.getName() + ".preserved-"));
        assertNotNull(preserved);
        assertEquals(1, preserved.length);
        assertArrayEquals(damaged, Files.readAllBytes(preserved[0].toPath()));
        assertTrue(store.missingAssets(dir).isEmpty());
        assertEquals("Repair corrupt", store.load(dir).data.optString("title"));
    }
    @Test public void unsupportedOlderAndFractionalSchemaNeverRollback() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Previous", 10, 10));
        store.save(dir, Scene.create("Latest", 10, 10));
        File base = new File(dir, "scene.json");
        for (Number schema : new Number[]{0, 1.5, 2}) {
            Scene future = Scene.create("Unsupported", 10, 10);
            Scene.put(future.data, "schema", schema);
            byte[] bytes = future.data.toString().getBytes(StandardCharsets.UTF_8);
            Files.write(base.toPath(), bytes);
            assertThrows(ProjectStore.UnsupportedSchemaException.class, () -> store.load(dir));
            assertArrayEquals(bytes, Files.readAllBytes(base.toPath()));
        }
    }
    @Test public void trailingJsonCannotBecomeCommittedGeneration() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Previous", 10, 10));
        store.save(dir, Scene.create("Latest", 10, 10));
        File base = new File(dir, "scene.json");
        byte[] malformed = (Scene.create("Invalid", 10, 10).data.toString() + "{}").getBytes(StandardCharsets.UTF_8);
        Files.write(base.toPath(), malformed);
        assertEquals("Previous", store.load(dir).data.optString("title"));
        File[] saved = dir.listFiles((d,n) -> n.startsWith("scene.json.preserved-"));
        assertNotNull(saved);
        assertEquals(1, saved.length);
        assertArrayEquals(malformed, Files.readAllBytes(saved[0].toPath()));
    }
    @Test public void stageCleanupAndTrashRejectPublishedOrForeignDirectories() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        store.save(dir, Scene.create("Safe", 10, 10));
        store.discardStage(dir);
        assertEquals("Safe", store.load(dir).data.optString("title"));
        assertThrows(IOException.class, () -> store.publish(dir));
        assertThrows(IOException.class, () -> store.restore(dir));
        assertThrows(IOException.class, () -> store.deleteTrashed(dir));
        ProjectStore foreign = store();
        assertThrows(IOException.class, () -> foreign.trash(dir));
        assertEquals(1, store.list(false).length);
    }
    @Test public void truncatedCentralDirectoryCannotPublishProject() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        Scene scene = Scene.create("Safe", 10, 10);
        store.save(dir, scene);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        ProjectBundle.write(dir, scene, out);
        byte[] valid = out.toByteArray();
        byte[] truncated = java.util.Arrays.copyOf(valid, valid.length - 22);
        assertThrows(IOException.class, () -> ProjectBundle.read(store, new java.io.ByteArrayInputStream(truncated)));
        assertEquals(1, store.list(false).length);
        assertEquals("Safe", store.load(dir).data.optString("title"));
    }
    @Test public void duplicateZipEntriesAndOversizeManifestCannotPublish() throws Exception {
        ProjectStore store = store();
        File dir = store.create();
        Scene scene = Scene.create("Safe", 10, 10);
        store.save(dir, scene);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out)) {
            for (String name : new String[]{"scene.json", "other.json"}) {
                zip.putNextEntry(new java.util.zip.ZipEntry(name));
                zip.write(scene.data.toString().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        byte[] duplicate = out.toByteArray();
        byte[] oldName = "other.json".getBytes(StandardCharsets.UTF_8);
        byte[] newName = "scene.json".getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i <= duplicate.length - oldName.length; i++) {
            boolean match = true;
            for (int j = 0; j < oldName.length; j++) if (duplicate[i+j] != oldName[j]) match = false;
            if (match) System.arraycopy(newName, 0, duplicate, i, newName.length);
        }
        assertThrows(IOException.class, () -> ProjectBundle.read(store, new java.io.ByteArrayInputStream(duplicate)));
        out.reset();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("scene.json"));
            byte[] chunk = new byte[32768];
            for (long n = 0; n <= ProjectStore.MAX_MANIFEST_BYTES; n += chunk.length) zip.write(chunk);
            zip.closeEntry();
        }
        assertThrows(IOException.class, () -> ProjectBundle.read(store, new java.io.ByteArrayInputStream(out.toByteArray())));
        assertEquals(1, store.list(false).length);
        assertEquals("Safe", store.load(dir).data.optString("title"));
    }
}
