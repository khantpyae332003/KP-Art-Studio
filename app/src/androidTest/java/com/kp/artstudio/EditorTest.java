package com.kp.artstudio;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;

@RunWith(AndroidJUnit4.class)
public class EditorTest {
    @Test public void projectRoundTripsAndExportsCompositedPixels() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File directory = store.create();
        Scene scene = Scene.create("မြန်မာ ภาษาไทย English", 24, 24);
        File red = asset(store, directory, Color.RED);
        File blue = asset(store, directory, Color.BLUE);
        JSONObject bottom = Scene.layer("image", "Base", 0, 0, 12, 12);
        Scene.put(bottom, "asset", red.getName());
        scene.layers().put(bottom);
        JSONObject top = Scene.layer("image", "Overlay", 0, 0, 12, 12);
        Scene.put(top, "asset", blue.getName());
        Scene.put(top, "opacity", 0.5);
        scene.layers().put(top);
        store.save(directory, scene);
        Scene reopened = store.load(directory);
        assertEquals(scene.data.optString("title"), reopened.data.optString("title"));
        assertEquals(top.optString("id"), reopened.layer(1).optString("id"));
        Bitmap result = SceneRenderer.render(directory, reopened, false);
        assertEquals(24, result.getWidth());
        assertEquals(Color.TRANSPARENT, result.getPixel(20, 20));
        int mixed = result.getPixel(5, 5);
        assertEquals(255, Color.alpha(mixed));
        assertTrue("red contribution", Math.abs(127 - Color.red(mixed)) <= 2);
        assertTrue("blue contribution", Math.abs(128 - Color.blue(mixed)) <= 2);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        assertTrue(result.compress(Bitmap.CompressFormat.PNG, 100, encoded));
        result.recycle();
        byte[] bytes = encoded.toByteArray();
        Bitmap decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        assertNotNull(decoded);
        assertEquals(Color.TRANSPARENT, decoded.getPixel(20, 20));
        assertEquals(mixed, decoded.getPixel(5, 5));
        decoded.recycle();

        Scene.put(reopened.layer(1), "hidden", true);
        Bitmap hidden = SceneRenderer.render(directory, reopened, true);
        assertEquals(Color.RED, hidden.getPixel(5, 5));
        assertEquals(Color.WHITE, hidden.getPixel(20, 20));
        hidden.recycle();
        if (Build.VERSION.SDK_INT >= 29) {
            Scene.put(reopened.layer(1), "hidden", false);
            Scene.put(reopened.layer(1), "opacity", 1);
            Scene.put(reopened.layer(1), "blend", "multiply");
            Bitmap multiplied = SceneRenderer.render(directory, reopened, false);
            assertEquals(Color.BLACK, multiplied.getPixel(5, 5));
            multiplied.recycle();
        }
    }

    @Test public void editableBundleRoundTripsAndRejectsParentPaths() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File directory = store.create();
        Scene scene = Scene.create("Bundle", 12, 12);
        File asset = asset(store, directory, Color.GREEN);
        JSONObject layer = Scene.layer("image", "Photo", 0, 0, 12, 12);
        Scene.put(layer, "asset", asset.getName());
        scene.layers().put(layer);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ProjectBundle.write(directory, scene, encoded);
        File restored = ProjectBundle.read(store, new ByteArrayInputStream(encoded.toByteArray()));
        Scene reopened = store.load(restored);
        assertEquals(layer.optString("id"), reopened.layer(0).optString("id"));
        Bitmap rendered = SceneRenderer.render(restored, reopened, false);
        assertEquals(Color.GREEN, rendered.getPixel(4, 4));
        rendered.recycle();

        ByteArrayOutputStream malformed = new ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(malformed)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("../fixture.image"));
            zip.write(1);
            zip.closeEntry();
        }
        int visible = store.list().length;
        assertThrows(java.io.IOException.class, () ->
                ProjectBundle.read(store, new ByteArrayInputStream(malformed.toByteArray())));
        assertEquals(visible, store.list().length);
        assertFalse(new File(restored.getParentFile(), "fixture.image").exists());
    }

    @Test public void createBlankAndReopenFromActivity() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        Intent launch = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Activity activity = instrumentation.startActivitySync(launch);
        try {
            instrumentation.runOnMainSync(() -> {
                Button blank = findButton(activity.getWindow().getDecorView(),
                        context.getString(R.string.blank));
                assertNotNull(blank);
                assertTrue(blank.performClick());
            });
            awaitDimensions(instrumentation, activity);
        } finally {
            instrumentation.runOnMainSync(activity::finish);
        }
        instrumentation.waitForIdleSync();
        Activity reopened = instrumentation.startActivitySync(launch);
        try {
            awaitDimensions(instrumentation, reopened);
            assertFalse(context.getPackageManager().checkPermission("android.permission.INTERNET",
                    context.getPackageName()) == android.content.pm.PackageManager.PERMISSION_GRANTED);
        } finally {
            instrumentation.runOnMainSync(reopened::finish);
        }
    }

    @Test public void editImportedPhotoUndoRedoAndExportThroughActivity() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        android.content.ContentResolver resolver = context.getContentResolver();
        android.content.ContentValues attributes = new android.content.ContentValues();
        attributes.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "kp-fixture-" + System.nanoTime() + ".png");
        attributes.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
        android.net.Uri source = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, attributes);
        assertNotNull(source);
        attributes.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "kp-result-" + System.nanoTime() + ".png");
        android.net.Uri output = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, attributes);
        assertNotNull(output);
        try {
            try (java.io.OutputStream stream = resolver.openOutputStream(source)) {
                Bitmap fixture = Bitmap.createBitmap(29, 21, Bitmap.Config.ARGB_8888);
                fixture.eraseColor(0xff222222);
                assertTrue(fixture.compress(Bitmap.CompressFormat.PNG, 100, stream));
                fixture.recycle();
            }
            Intent launch = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            MainActivity activity = (MainActivity) instrumentation.startActivitySync(launch);
            try {
                // Deliver the same URI result as the system document picker at the activity boundary.
                instrumentation.runOnMainSync(() -> activity.onActivityResult(10, Activity.RESULT_OK,
                        new Intent().setData(source)));
                awaitText(instrumentation, activity, activity.getString(R.string.dimensions, 29, 21));
                click(instrumentation, activity, R.string.rotate);
                awaitText(instrumentation, activity, activity.getString(R.string.dimensions, 21, 29));
                click(instrumentation, activity, R.string.undo);
                awaitText(instrumentation, activity, activity.getString(R.string.dimensions, 29, 21));
                click(instrumentation, activity, R.string.redo);
                awaitText(instrumentation, activity, activity.getString(R.string.dimensions, 21, 29));
                instrumentation.runOnMainSync(() -> activity.onActivityResult(12, Activity.RESULT_OK,
                        new Intent().setData(output)));
                awaitText(instrumentation, activity, activity.getString(R.string.dimensions, 21, 29));
                try (java.io.InputStream stream = resolver.openInputStream(output)) {
                    Bitmap exported = android.graphics.BitmapFactory.decodeStream(stream);
                    assertNotNull(exported);
                    assertEquals(21, exported.getWidth());
                    assertEquals(29, exported.getHeight());
                    assertEquals(0xff222222, exported.getPixel(10, 10));
                    exported.recycle();
                }
            } finally {
                instrumentation.runOnMainSync(activity::finish);
            }
            instrumentation.waitForIdleSync();
            Activity reopened = instrumentation.startActivitySync(launch);
            try {
                awaitText(instrumentation, reopened, reopened.getString(R.string.dimensions, 21, 29));
                Bitmap screenshot = instrumentation.getUiAutomation().takeScreenshot();
                assertNotNull(screenshot);
                try (java.io.OutputStream screenshotFile = context.openFileOutput("test-editor.png", Context.MODE_PRIVATE)) {
                    assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, screenshotFile));
                }
                screenshot.recycle();
            } finally {
                instrumentation.runOnMainSync(reopened::finish);
            }
        } finally {
            resolver.delete(source, null, null);
            resolver.delete(output, null, null);
        }
    }

    private static void click(Instrumentation instrumentation, Activity activity, int label) {
        instrumentation.runOnMainSync(() -> {
            Button button = findButton(activity.getWindow().getDecorView(), activity.getString(label));
            assertNotNull(button);
            assertTrue(button.isEnabled());
            assertTrue(button.performClick());
        });
    }

    private static void awaitDimensions(Instrumentation instrumentation, Activity activity) throws Exception {
        awaitText(instrumentation, activity, activity.getString(R.string.dimensions, 1080, 1080));
    }

    private static void awaitText(Instrumentation instrumentation, Activity activity, String text) throws Exception {
        boolean[] found = {false};
        for (int attempt = 0; attempt < 100; attempt++) {
            instrumentation.runOnMainSync(() -> found[0] =
                    containsText(activity.getWindow().getDecorView(), text));
            if (found[0]) return;
            Thread.sleep(50);
        }
        fail("Expected editor text: " + text);
    }

    private static boolean containsText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsText(group.getChildAt(i), text)) return true;
            }
        }
        return false;
    }

    private static Button findButton(View view, String text) {
        if (view instanceof Button && text.contentEquals(((Button) view).getText())) return (Button) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                Button match = findButton(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static File asset(ProjectStore store, File folder, int color) throws Exception {
        Bitmap fixture = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        fixture.eraseColor(color);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        assertTrue(fixture.compress(Bitmap.CompressFormat.PNG, 100, bytes));
        fixture.recycle();
        try (ByteArrayInputStream input = new ByteArrayInputStream(bytes.toByteArray())) {
            return store.importAsset(folder, input);
        }
    }
}
