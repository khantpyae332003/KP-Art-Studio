package com.kp.artstudio;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class CanvasColorSamplerTest {
    @Test public void samplesActualPixelsAndRejectsTransparentArea() {
        Bitmap b = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888);
        try {
            b.setPixel(0, 0, Color.RED);
            b.setPixel(1, 1, 0x80336699);
            b.setPixel(2, 2, Color.BLUE);
            assertEquals(Integer.valueOf(Color.RED), CanvasColorSampler.sample(b, 0, 0));
            assertEquals(Integer.valueOf(b.getPixel(1, 1) | 0xff000000), CanvasColorSampler.sample(b, 500, 500));
            assertEquals(Integer.valueOf(Color.BLUE), CanvasColorSampler.sample(b, 1000, 1000));
            assertEquals(Integer.valueOf(Color.BLUE), CanvasColorSampler.sample(b, 2000, 2000));
            assertNull(CanvasColorSampler.sample(b, 1000, 0));
        } finally { b.recycle(); }
    }
}
