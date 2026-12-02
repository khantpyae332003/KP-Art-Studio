package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TextStyleRenderTest {
    @Test public void gradientAndShadowUseExistingRendererAfterReload() throws Exception {
        Scene scene = Scene.create("", 256, 160);
        JSONObject text = Scene.layer("text", "", 8, 8, 240, 144);
        Scene.put(text, "text", "KP ART");
        Scene.put(text, "fontSize", 44);
        Scene.put(text, "color", Color.WHITE);
        scene.layers().put(text);
        Bitmap original = SceneRenderer.render(null, scene, false);
        Scene.put(text, "textGradientStart", Color.RED);
        Scene.put(text, "textGradientEnd", Color.BLUE);
        Scene.put(text, "shadowRadius", 0);
        Bitmap styled = SceneRenderer.render(null, Scene.parse(scene.data.toString()), false);
        Scene.put(text, "shadowRadius", 12);
        Scene.put(text, "shadowDx", 8);
        Scene.put(text, "shadowDy", 8);
        Scene.put(text, "shadowColor", Color.GREEN);
        Bitmap shadowed = SceneRenderer.render(null, Scene.parse(scene.data.toString()), false);
        try {
            assertFalse(original.sameAs(styled));
            assertFalse(styled.sameAs(shadowed));
            boolean tinted = false;
            for (int y = 0; y < styled.getHeight(); y++) for (int x = 0; x < styled.getWidth(); x++) {
                int color = styled.getPixel(x, y);
                if (Color.alpha(color) > 200 && Color.green(color) < 30
                        && Color.red(color) + Color.blue(color) > 150) tinted = true;
            }
            assertTrue("gradient should color glyphs", tinted);
        } finally { original.recycle(); styled.recycle(); shadowed.recycle(); }
    }
}
