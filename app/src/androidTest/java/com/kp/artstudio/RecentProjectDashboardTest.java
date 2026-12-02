package com.kp.artstudio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(AndroidJUnit4.class)
public final class RecentProjectDashboardTest {
    @Test public void cardBindsActualBitmapAndOpensExactlyOnce() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        AtomicInteger opened = new AtomicInteger();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            RecentProjectCard card = new RecentProjectCard(context, "Project 1", "320 × 180", opened::incrementAndGet);
            Bitmap bitmap = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888);
            card.setThumbnail(bitmap);
            assertSame(bitmap, ((BitmapDrawable) ((ImageView) card.getChildAt(0)).getDrawable()).getBitmap());
            assertEquals("Project 1, 320 × 180", card.getContentDescription().toString());
            assertEquals("android.widget.Button", card.getAccessibilityClassName().toString());
            assertTrue(card.isFocusable());
            assertTrue(card.performClick());
            assertEquals(1, opened.get());
            bitmap.recycle();
        });
    }

    @Test public void thumbnailUsesSavedCompositionAndPreservesAspectRatio() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File root = Files.createTempDirectory(context.getCacheDir().toPath(), "recent-project-").toFile();
        try {
            ProjectStore store = new ProjectStore(root);
            File folder = store.create();
            Scene scene = Scene.create("Local design", 320, 160);
            scene.layers().put(StudioLayout.shape("Color", "rectangle", 0, 0, 320, 160, Color.RED));
            store.save(folder, scene);
            Scene saved = store.load(folder);
            Bitmap preview = MainActivity.projectThumbnail(folder, saved);
            try {
                assertEquals(192, preview.getWidth());
                assertEquals(96, preview.getHeight());
                assertEquals(Color.RED, preview.getPixel(96, 48));
            } finally {
                preview.recycle();
            }
        } finally {
            delete(root);
        }
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) delete(child);
        file.delete();
    }
}
