package com.kp.artstudio;

import static org.junit.Assert.*;
import android.graphics.Bitmap;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;

@RunWith(AndroidJUnit4.class)
public final class TypographyPresetsTest {
    @Test public void presetPreservesEditableContentAndRoundTrips() {
        Scene scene = Scene.create("", 320, 160);
        JSONObject layer = Scene.layer("text", "caption", 10, 20, 240, 100);
        Scene.put(layer, "text", "မြန်မာ ภาษาไทย English");
        Scene.put(layer, "fontSize", 42);
        Scene.put(layer, "angle", 15);
        scene.layers().put(layer);
        String before = scene.data.toString();
        TypographyPresets.apply(layer, 3);
        Scene restored = Scene.parse(scene.data.toString());
        JSONObject saved = restored.layer(0);
        assertEquals(layer.optString("id"), saved.optString("id"));
        assertEquals("မြန်မာ ภาษาไทย English", saved.optString("text"));
        assertEquals(42, saved.optInt("fontSize"));
        assertEquals(15, saved.optInt("angle"));
        assertEquals(10, saved.optInt("x"));
        assertTrue(saved.has("textBgColor"));
        TypographyPresets.apply(saved, 2);
        assertFalse(saved.has("textBgColor"));
        assertEquals(3, saved.optInt("textStrokeWidth"));
        assertFalse(Scene.parse(before).layer(0).has("textBgColor"));
    }
    @Test public void actualPreviewDiffersByPreset() {
        Bitmap first = TypographyPresets.preview(0, "KP Art Studio");
        Bitmap second = TypographyPresets.preview(3, "KP Art Studio");
        try {
            assertFalse(first.sameAs(second));
            assertEquals(320, second.getWidth());
        } finally { first.recycle(); second.recycle(); }
    }
}
