package com.kp.artstudio;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class LayerInspectorTest {
    @Test public void rowShowsTypeVisibilityLockAndSelection() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            JSONObject layer = Scene.layer("text", "Caption", 0, 0, 100, 50);
            Scene.put(layer, "hidden", true);
            Scene.put(layer, "locked", true);
            TextView row = MainActivity.layerInspectorRow(context, layer, true);
            String label = row.getText().toString();
            assertTrue(label.contains("Caption"));
            assertTrue(label.contains(context.getString(R.string.text)));
            assertTrue(label.contains(context.getString(R.string.hidden)));
            assertTrue(label.contains(context.getString(R.string.locked)));
            assertTrue(row.isSelected());
            assertNotNull(row.getCompoundDrawables()[0]);
            Scene.put(layer, "hidden", false);
            Scene.put(layer, "locked", false);
            TextView normal = MainActivity.layerInspectorRow(context, layer, false);
            assertFalse(normal.isSelected());
            assertFalse(normal.getText().toString().contains(context.getString(R.string.hidden)));
            assertFalse(normal.getText().toString().contains(context.getString(R.string.locked)));
        });
    }
}
