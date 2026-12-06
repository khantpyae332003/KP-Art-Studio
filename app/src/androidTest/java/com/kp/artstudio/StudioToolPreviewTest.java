package com.kp.artstudio;

import static org.junit.Assert.*;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class StudioToolPreviewTest {
    @Test public void brushPreviewRendersDistinctRealStrokes() {
        Bitmap pen = StudioToolPreview.brush("pen");
        Bitmap marker = StudioToolPreview.brush("marker");
        try {
            assertEquals(96, pen.getWidth());
            assertEquals(48, pen.getHeight());
            assertEquals(0, pen.getPixel(0, 0));
            assertFalse(pen.sameAs(marker));
            for (String id : new String[]{"pen", "marker", "pencil", "ink", "airbrush", "neon"}) {
                Bitmap preview = StudioToolPreview.brush(id);
                try {
                    boolean visible = false;
                    for (int y = 0; y < preview.getHeight(); y++) {
                        for (int x = 0; x < preview.getWidth(); x++) {
                            visible |= (preview.getPixel(x, y) >>> 24) != 0;
                        }
                    }
                    assertTrue(id, visible);
                } finally { preview.recycle(); }
            }
        } finally { pen.recycle(); marker.recycle(); }
    }

    @Test public void fontRowKeepsMultilingualTextAndSelectedStyle() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String mixed = "မြန်မာ ภาษาไทย English";
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            LinearLayout row = StudioToolPreview.fontRow(context, "Bold", mixed, "sans-serif", Typeface.BOLD, true);
            TextView preview = (TextView) row.getChildAt(1);
            assertEquals(mixed, preview.getText().toString());
            assertTrue(preview.getTypeface().isBold());
            assertTrue(row.isSelected());
        });
    }
}
