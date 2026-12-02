package com.kp.artstudio;

import static org.junit.Assert.*;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ExportPreviewTest {
    @Test public void dimensionsPreserveRequestedAspectAndBoundMemory() {
        assertArrayEquals(new int[]{320, 160}, ExportPreview.dimensions(4000, 2000));
        assertArrayEquals(new int[]{1, 320}, ExportPreview.dimensions(1, 4096));
        assertArrayEquals(new int[]{12, 8}, ExportPreview.dimensions(12, 8));
        try {
            ExportPreview.dimensions(0, 100);
            fail("invalid dimensions accepted");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void realRendererPreservesAlphaAndJpegBackground() throws Exception {
        Scene scene = Scene.create("", 100, 100);
        Bitmap alpha = ExportPreview.render(null, scene, false, 200, 100);
        Bitmap jpeg = ExportPreview.render(null, scene, true, 200, 100);
        try {
            assertEquals(200, alpha.getWidth());
            assertEquals(100, alpha.getHeight());
            assertEquals(Color.TRANSPARENT, alpha.getPixel(0, 0));
            assertEquals(Color.WHITE, jpeg.getPixel(0, 0));
        } finally { alpha.recycle(); jpeg.recycle(); }
    }
}
