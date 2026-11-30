package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.kp.artstudio.creative.color.AndroidColorPipeline;
import com.kp.artstudio.creative.color.ColorAdjustmentSpec;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CreativeColorInstrumentedTest {
    @Test public void extendedPipelinePreservesOriginalBitmapAndAlphaEdges() throws Exception {
        Bitmap source = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                if (x < 8) source.setPixel(x, y, Color.TRANSPARENT);
                else if (x < 16) source.setPixel(x, y, Color.argb(128, 80, 120, 160));
                else source.setPixel(x, y, Color.argb(255, 60 + x * 4, 90 + y * 3, 140));
            }
        }
        Bitmap processed = null;
        try {
            JSONObject layer = new JSONObject();
            layer.put("id", "creative-test");
            layer.put("filter", "cinematic_teal_orange");
            layer.put("filterIntensity", 0.8);
            layer.put("vibrance", 0.3);
            layer.put("vignette", 0.4);
            layer.put("grain", 0.25);

            int originalPixel = source.getPixel(10, 10);
            long t0 = android.os.SystemClock.elapsedRealtime();
            processed = AndroidColorPipeline.processExtended(source, layer, false);
            long elapsedMs = android.os.SystemClock.elapsedRealtime() - t0;
            android.util.Log.i("KPColorTest", "extended_pipeline_32x32_ms=" + elapsedMs);

            assertNotSame(source, processed);
            assertEquals(Color.TRANSPARENT, processed.getPixel(2, 10));
            assertEquals(128, Color.alpha(processed.getPixel(10, 10)));
            assertEquals(originalPixel, source.getPixel(10, 10)); // Android premultiplied round-trip can quantize RGB.

            int[][] hist = AndroidColorPipeline.computeHistogram(processed);
            int totalLuma = 0;
            for (int c : hist[3]) totalLuma += c;
            assertEquals(24 * 32, totalLuma);
        } finally {
            if (processed != null && processed != source) processed.recycle();
            source.recycle();
        }
    }

    @Test public void neutralAdjustmentsReturnSameBitmapInstance() {
        Bitmap source = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
        source.eraseColor(Color.BLUE);
        try {
            JSONObject layer = new JSONObject();
            assertFalse(ColorAdjustmentSpec.hasExtendedAdjustments(layer));
            Bitmap result = AndroidColorPipeline.processExtended(source, layer, false);
            assertSame(source, result);
        } finally {
            source.recycle();
        }
    }
}
