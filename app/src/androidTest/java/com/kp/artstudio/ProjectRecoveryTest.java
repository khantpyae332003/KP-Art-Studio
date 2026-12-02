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
}
