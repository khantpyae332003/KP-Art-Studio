package com.kp.artstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class BrushSettingsTest {
    @Test public void legacyPenMirrorsAndPreservesOpacityAfterSerialization() throws Exception {
        Scene scene = Scene.create("", 100, 100);
        JSONObject stroke = Scene.layer("stroke", "", 0, 0, 100, 100);
        Scene.put(stroke, "brush", "pen");
        Scene.put(stroke, "color", Color.RED);
        Scene.put(stroke, "strokeWidth", 8);
        Scene.put(stroke, "opacity", 0.5);
        Scene.put(stroke, "symmetry", "quad");
        JSONArray points = new JSONArray();
        points.put(0.2); points.put(0.3);
        Scene.put(stroke, "points", points);
        scene.layers().put(stroke);
        Bitmap bitmap = SceneRenderer.render(null, Scene.parse(scene.data.toString()), false);
        try {
            for (int x : new int[]{20, 80}) for (int y : new int[]{30, 70}) {
                assertEquals(128, Color.alpha(bitmap.getPixel(x, y)), 1);
            }
            assertEquals(0, Color.alpha(bitmap.getPixel(50, 50)));
        } finally { bitmap.recycle(); }
    }

    @Test public void optionsPersistInNewStrokeAndClampInvalidInput() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            EditorCanvas canvas = new EditorCanvas(context, null);
            canvas.setBrush("airbrush", Color.WHITE, 12);
            canvas.setBrushOptions(42, 25, "vertical");
            JSONObject layer = canvas.strokeLayer("", Scene.create("", 100, 100), new JSONArray());
            assertEquals(0.42, layer.optDouble("opacity"), 0.001);
            assertEquals(0.25, layer.optDouble("brushHardness"), 0.001);
            assertEquals("vertical", layer.optString("symmetry"));
            canvas.setBrushOptions(-1, 999, "unknown");
            JSONObject clamped = canvas.strokeLayer("", Scene.create("", 100, 100), new JSONArray());
            assertEquals(0.0, clamped.optDouble("opacity"), 0.001);
            assertFalse(clamped.has("brushHardness"));
            assertFalse(clamped.has("symmetry"));
        });
    }
}
