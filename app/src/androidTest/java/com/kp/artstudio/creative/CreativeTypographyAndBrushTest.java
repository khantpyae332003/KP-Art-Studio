package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.kp.artstudio.creative.brush.BrushEngine;
import com.kp.artstudio.creative.text.TypographyEngine;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CreativeTypographyAndBrushTest {
    @Test public void mixedMyanmarThaiEnglishTypographyRendersWithStrokeAndBackground() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(320, 140, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            JSONObject layer = new JSONObject();
            layer.put("type", "text");
            layer.put("text", "မြန်မာစာ · ภาษาไทย · KP Art");
            layer.put("fontSize", 26);
            layer.put("color", Color.WHITE);
            layer.put("textStrokeWidth", 3.0);
            layer.put("textStrokeColor", Color.BLACK);
            layer.put("textBgColor", 0xFF1F2937);
            layer.put("textBgPadding", 10.0);
            layer.put("letterSpacing", 0.05);

            TypographyEngine.draw(canvas, new RectF(10, 10, 310, 130), layer, 255, null);

            assertEquals(Color.TRANSPARENT, bitmap.getPixel(2, 2));
            assertEquals(0xFF1F2937, bitmap.getPixel(18, 18));

            int nonBgPixels = 0;
            for (int y = 10; y < 130; y++) {
                for (int x = 10; x < 310; x++) {
                    if (bitmap.getPixel(x, y) != 0xFF1F2937) nonBgPixels++;
                }
            }
            assertTrue("Expected shaped text glyphs to render", nonBgPixels > 100);
        } finally {
            bitmap.recycle();
        }
    }

    @Test public void brushEngineSymmetryAndNeonRenderInAllQuadrants() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            JSONObject layer = new JSONObject();
            layer.put("type", "stroke");
            layer.put("brush", BrushEngine.BRUSH_NEON);
            layer.put("color", Color.CYAN);
            layer.put("strokeWidth", 6);
            layer.put("symmetry", BrushEngine.SYMMETRY_QUAD);
            layer.put("points", new JSONArray("[0.2, 0.2, 0.25, 0.25]"));

            BrushEngine.draw(canvas, new RectF(0, 0, 100, 100), layer, 255);

            assertNotEquals(Color.TRANSPARENT, bitmap.getPixel(22, 22));
            assertNotEquals(Color.TRANSPARENT, bitmap.getPixel(78, 22));
            assertNotEquals(Color.TRANSPARENT, bitmap.getPixel(22, 78));
            assertNotEquals(Color.TRANSPARENT, bitmap.getPixel(78, 78));
        } finally {
            bitmap.recycle();
        }
    }
}
