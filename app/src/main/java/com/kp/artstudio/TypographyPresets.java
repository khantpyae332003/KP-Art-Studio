package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import org.json.JSONObject;
import java.util.Collections;

/** Original editable style combinations built only from existing scene fields. */
final class TypographyPresets {
    private TypographyPresets() {}

    static void apply(JSONObject layer, int index) {
        if (index < 0 || index > 3 || !"text".equals(layer.optString("type"))) {
            throw new IllegalArgumentException("Invalid text preset");
        }
        // Preserve text, ID, dimensions, position, size, angle and opacity.
        Scene.put(layer, "fontFamily", index == 1 ? "serif" : "sans-serif");
        Scene.put(layer, "fontStyle", index == 1 ? 3 : (index == 0 ? 0 : 1));
        Scene.put(layer, "color", index == 1 ? 0xffffe2a6 : 0xffffffff);
        Scene.put(layer, "letterSpacing", index == 1 ? 0.08 : 0.0);
        Scene.put(layer, "alignment", "center");
        Scene.put(layer, "lineSpacing", 1.0);
        Scene.put(layer, "underline", false);
        Scene.put(layer, "strike", false);
        Scene.put(layer, "textStrokeWidth", index == 2 ? 3 : 0);
        Scene.put(layer, "textStrokeColor", 0xff111827);
        layer.remove("textBgColor");
        layer.remove("textGradientStart");
        layer.remove("textGradientEnd");
        if (index == 3) {
            Scene.put(layer, "textBgColor", 0xff43386a);
            Scene.put(layer, "textBgPadding", 12);
            Scene.put(layer, "textBgRadius", 16);
        }
    }

    static Bitmap preview(int index, String text) {
        Scene scene = Scene.create("", 320, 160);
        JSONObject layer = Scene.layer("text", "", 10, 10, 300, 140);
        Scene.put(layer, "text", text);
        Scene.put(layer, "fontSize", 27);
        apply(layer, index);
        scene.layers().put(layer);
        Bitmap bitmap = Bitmap.createBitmap(320, 160, Bitmap.Config.ARGB_8888);
        try {
            SceneRenderer.draw(new Canvas(bitmap), scene, Collections.emptyMap());
            return bitmap;
        } catch (RuntimeException | OutOfMemoryError error) {
            bitmap.recycle();
            throw error;
        }
    }
}
