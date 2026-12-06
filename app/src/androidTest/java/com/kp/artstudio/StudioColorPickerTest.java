package com.kp.artstudio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.graphics.Color;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class StudioColorPickerTest {
    @Test public void hexValidationRejectsInvalidInput() {
        assertEquals(Integer.valueOf(0xff11aa77), StudioColorPicker.parse("#11aa77"));
        assertNull(StudioColorPicker.parse("#123"));
        assertNull(StudioColorPicker.parse("#GG0000"));
        assertNull(StudioColorPicker.parse(null));
    }

    @Test public void hexAndSlidersStayInSync() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            StudioColorPicker picker = new StudioColorPicker(context, Color.BLACK);
            EditText hex = (EditText) picker.getChildAt(1);
            SeekBar red = (SeekBar) ((LinearLayout) picker.getChildAt(2)).getChildAt(1);
            SeekBar green = (SeekBar) ((LinearLayout) picker.getChildAt(3)).getChildAt(1);
            SeekBar blue = (SeekBar) ((LinearLayout) picker.getChildAt(4)).getChildAt(1);
            assertEquals("#000000", hex.getText().toString());
            hex.setText("#123456");
            assertEquals(18, red.getProgress());
            assertEquals(52, green.getProgress());
            assertEquals(86, blue.getProgress());
            assertEquals(Integer.valueOf(0xff123456), picker.selectedColor());
            assertNotNull(picker.getChildAt(0).getBackground());
            red.setProgress(255);
            assertEquals("#FF3456", hex.getText().toString());
            assertEquals(Integer.valueOf(0xffff3456), picker.selectedColor());
            hex.setText("#FFFF");
            assertNull(picker.selectedColor());
            green.setProgress(0);
            assertEquals("#FF0056", hex.getText().toString());
            assertEquals(Integer.valueOf(0xffff0056), picker.selectedColor());
        });
    }
}
