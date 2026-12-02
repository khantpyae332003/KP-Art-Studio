package com.kp.artstudio;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

public class SceneTest {
    @Test public void flattenKeepsOriginalSceneAvailableToHistory() {
        Scene scene = Scene.create("Composition", 480, 270);
        scene.layers().put(Scene.layer("shape", "Background", 0, 0, 480, 270));
        scene.layers().put(Scene.layer("text", "Title", 20, 20, 300, 90));
        Scene flattened = scene.withFlattenedImage("flattened.image", "Flattened");
        assertEquals(2, scene.layers().length());
        assertEquals(1, flattened.layers().length());
        assertEquals("flattened.image", flattened.layer(0).optString("asset"));
        assertEquals(480, flattened.width());
        assertEquals(270, flattened.height());
    }

    @Test public void projectSearchPreservesRecencyOrSortsMatchingTitles() {
        String[] names = {"Zebra", "Apple", "Thai study", "Apricot"};
        assertEquals(java.util.Arrays.asList(0, 1, 2, 3), ProjectCatalog.matches(names, "", false));
        assertEquals(java.util.Arrays.asList(1, 3), ProjectCatalog.matches(names, "  AP ", true));
        assertTrue(ProjectCatalog.matches(names, "missing", true).isEmpty());
    }

    @Test public void lightweightHistoryKeepsTheLatestHundredOperations() {
        SceneHistory history = new SceneHistory();
        for (int i = 0; i < 110; i++) {
            history.push(Scene.create("Edit " + i, 10, 10).data.toString());
        }
        for (int i = 109; i >= 10; i--) {
            assertEquals("Edit " + i, history.pop().data.optString("title"));
        }
        assertTrue(history.isEmpty());
    }

    @Test public void copiedSceneIsIndependentOfHistory() {
        Scene original = Scene.create("Project", 800, 600);
        JSONObject text = Scene.layer("text", "Text", 6, 7, 70, 30);
        Scene.put(text, "text", "မြန်မာ · ภาษาไทย · English");
        original.layers().put(text);

        Scene edited = original.copy();
        Scene.put(edited.layer(0), "x", 22);
        Scene.put(edited.layer(0), "text", "Edited");
        edited.layers().put(Scene.layer("image", "Photo", 0, 0, 40, 20));

        assertEquals(6, Scene.value(original.layer(0), "x", -1), 0);
        assertEquals("မြန်မာ · ภาษาไทย · English", original.layer(0).optString("text"));
        assertEquals(1, original.layers().length());
        assertEquals(2, edited.layers().length());
        assertEquals(original.layer(0).optString("id"), edited.layer(0).optString("id"));
        assertNotEquals(edited.layer(0).optString("id"), edited.layer(1).optString("id"));
    }
    @Test public void hundredUndoAndRedoOperationsPreserveEverySnapshot() {
        SceneHistory undo = new SceneHistory(), redo = new SceneHistory();
        Scene current = Scene.create("Edit 0", 128, 128);
        for (int i = 1; i <= 100; i++) {
            undo.push(current.data.toString());
            current = Scene.create("Edit " + i, 128, 128);
        }
        for (int i = 99; i >= 0; i--) {
            redo.push(current.data.toString());
            current = undo.pop();
            assertEquals("Edit " + i, current.data.optString("title"));
        }
        assertTrue(undo.isEmpty());
        for (int i = 1; i <= 100; i++) {
            undo.push(current.data.toString());
            current = redo.pop();
            assertEquals("Edit " + i, current.data.optString("title"));
        }
        assertTrue(redo.isEmpty());
    }
}
