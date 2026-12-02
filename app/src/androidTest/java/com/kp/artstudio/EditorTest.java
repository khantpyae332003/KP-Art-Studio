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
    @Test public void persistedInputLevelsMapBlackWhiteAndMidtone() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Levels", 36, 12);
        int[] values = {32, 112, 192};
        for (int i = 0; i < values.length; i++) {
            int value = values[i];
            JSONObject photo = Scene.layer("image", "Photo", i * 12, 0, 12, 12);
            Scene.put(photo, "asset", asset(store, folder, Color.rgb(value, value, value)).getName());
            Scene.put(photo, "blackPoint", 32);
            Scene.put(photo, "whitePoint", 192);
            scene.layers().put(photo);
        }
        store.save(folder, scene);
        Bitmap result = SceneRenderer.render(folder, store.load(folder), false);
        try {
            assertEquals(Color.BLACK, result.getPixel(6, 6));
            assertEquals(128, Color.red(result.getPixel(18, 6)), 1);
            assertEquals(Color.WHITE, result.getPixel(30, 6));
        } finally {
            result.recycle();
        }
    }

    @Test public void savedFilterPresetsRetainOrderAndIntensityAcrossLayers() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs = context.getSharedPreferences("preset-test-" + System.nanoTime(), 0);
        JSONObject source = Scene.layer("image", "Photo", 0, 0, 20, 20);
        Scene.put(source, "filter", "warm");
        org.json.JSONArray stack = new org.json.JSONArray();
        stack.put("retro");
        stack.put("noir");
        Scene.put(source, "filterStack", stack);
        Scene.put(source, "filterIntensity", .4);
        assertTrue(SavedFilters.save(prefs, "Studio", source));
        assertFalse(SavedFilters.save(prefs, "Studio", source));
        stack.remove(0);
        JSONObject target = Scene.layer("image", "Other photo", 0, 0, 40, 30);
        SavedFilters.apply(target, SavedFilters.get(prefs, "Studio"));
        assertEquals("warm", target.optString("filter"));
        assertEquals("retro", target.getJSONArray("filterStack").getString(0));
        assertEquals("noir", target.getJSONArray("filterStack").getString(1));
        assertEquals(.4, target.getDouble("filterIntensity"), .0001);
        assertEquals(40, target.getInt("w"));
        SavedFilters.remove(prefs, "Studio");
        assertTrue(SavedFilters.names(prefs).isEmpty());
    }

    @Test public void batchFilterEncodesMonochromeAndPreservesSource() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        File input = asset(store, folder, Color.RED);
        File output = new File(folder, "mono.png");
        QuickImage.encode(input, output, "image/png", 24, 100, "mono");
        Bitmap encoded = android.graphics.BitmapFactory.decodeFile(output.getPath());
        Bitmap original = ProjectStore.decode(input, 24);
        assertNotNull(encoded);
        try {
            int pixel = encoded.getPixel(5, 5);
            assertEquals(Color.red(pixel), Color.green(pixel));
            assertEquals(Color.green(pixel), Color.blue(pixel));
            assertEquals(255, Color.alpha(pixel));
            assertEquals(Color.RED, original.getPixel(5, 5));
        } finally {
            encoded.recycle();
            original.recycle();
        }
    }

    @Test public void stackedFiltersApplyInOrderAfterReopen() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Stack", 12, 12);
        JSONObject photo = Scene.layer("image", "Input", 0, 0, 12, 12);
        Scene.put(photo, "asset", asset(store, folder, Color.rgb(31, 73, 125)).getName());
        Scene.put(photo, "filter", "invert");
        Scene.put(photo, "filterStack", new org.json.JSONArray("[\"invert\"]"));
        scene.layers().put(photo);
        store.save(folder, scene);
        Bitmap restored = SceneRenderer.render(folder, store.load(folder), false);
        try {
            assertEquals(Color.rgb(31, 73, 125), restored.getPixel(6, 6));
        } finally {
            restored.recycle();
        }
        java.util.Set<Integer> tones = new java.util.HashSet<>();
        photo.remove("filterStack");
        for (String preset : new String[]{"natural", "cinematic", "retro", "pastel", "noir"}) {
            Scene.put(photo, "filter", preset);
            Bitmap result = SceneRenderer.render(folder, scene, false);
            tones.add(result.getPixel(6, 6));
            result.recycle();
        }
        assertEquals(5, tones.size());
    }

    @Test public void editableVectorLineAndOutlineRenderAfterSaving() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Vectors", 100, 100);
        JSONObject rectangle = StudioLayout.shape("Rectangle", "rectangle", 10, 10, 30, 30, Color.RED);
        Scene.put(rectangle, "shapeStroke", 6);
        Scene.put(rectangle, "shapeStrokeColor", Color.BLUE);
        scene.layers().put(rectangle);
        JSONObject line = StudioLayout.shape("Line", "line", 55, 55, 30, 30, Color.GREEN);
        Scene.put(line, "shapeStroke", 6);
        scene.layers().put(line);
        store.save(folder, scene);
        Bitmap result = SceneRenderer.render(folder, store.load(folder), false);
        try {
            assertEquals(Color.RED, result.getPixel(25, 25));
            assertEquals(Color.BLUE, result.getPixel(10, 25));
            assertEquals(Color.GREEN, result.getPixel(70, 70));
            assertEquals(Color.TRANSPARENT, result.getPixel(58, 58));
        } finally {
            result.recycle();
        }
    }

    @Test public void brushOpacityAndSmoothingAffectRenderedStroke() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Stroke", 100, 100);
        JSONObject stroke = Scene.layer("stroke", "Pen", 0, 0, 100, 100);
        Scene.put(stroke, "points", new org.json.JSONArray("[0.2,0.8,0.5,0.2,0.8,0.8]"));
        Scene.put(stroke, "strokeWidth", 8);
        Scene.put(stroke, "opacity", .5);
        scene.layers().put(stroke);
        Bitmap raw = SceneRenderer.render(folder, scene, false);
        Scene.put(stroke, "smooth", true);
        store.save(folder, scene);
        Bitmap smooth = SceneRenderer.render(folder, store.load(folder), false);
        try {
            assertTrue(Color.alpha(raw.getPixel(50, 20)) >= 120);
            assertEquals(0, Color.alpha(smooth.getPixel(50, 20)));
            assertEquals(128, Color.alpha(smooth.getPixel(50, 35)));
        } finally {
            raw.recycle();
            smooth.recycle();
        }
    }

    @Test public void textGradientChangesFillAndLeavesTransparentCanvas() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Gradient", 180, 100);
        JSONObject text = Scene.layer("text", "Text", 10, 10, 150, 80);
        Scene.put(text, "text", "KP");
        Scene.put(text, "fontSize", 52);
        Scene.put(text, "color", Color.RED);
        Scene.put(text, "textGradient", Color.BLUE);
        Scene.put(text, "textShadow", 0);
        scene.layers().put(text);
        store.save(folder, scene);
        Bitmap gradient = SceneRenderer.render(folder, store.load(folder), false);
        try {
            assertEquals(Color.TRANSPARENT, gradient.getPixel(0, 0));
            int low = 255, high = 0;
            for (int y = 10; y < 90; y++) {
                for (int x = 10; x < 160; x++) {
                    int pixel = gradient.getPixel(x, y);
                    if (Color.alpha(pixel) != 255) continue;
                    low = Math.min(low, Color.blue(pixel));
                    high = Math.max(high, Color.blue(pixel));
                }
            }
            assertTrue(high - low > 60);
        } finally {
            gradient.recycle();
        }
    }

    @Test public void histogramCountsVisiblePixelsByLuminance() {
        Bitmap sample = Bitmap.createBitmap(new int[]{Color.BLACK, Color.WHITE, Color.WHITE,
                Color.GREEN, Color.TRANSPARENT}, 5, 1, Bitmap.Config.ARGB_8888);
        try {
            int[] bins = ImageHistogram.luminance(sample);
            assertEquals(1, bins[0]);
            assertEquals(2, bins[63]);
            assertEquals(1, bins[45]);
            assertEquals(4, java.util.Arrays.stream(bins).sum());
        } finally {
            sample.recycle();
        }
    }

    @Test public void textEffectsSurviveReopenAndRenderSeparately() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Text effects", 180, 100);
        JSONObject text = Scene.layer("text", "Text", 10, 10, 150, 80);
        Scene.put(text, "text", "KP");
        Scene.put(text, "fontSize", 42);
        Scene.put(text, "textBackground", Color.BLUE);
        Scene.put(text, "textShadow", 0);
        scene.layers().put(text);
        Bitmap plain = SceneRenderer.render(folder, scene, false);
        assertEquals(Color.BLUE, plain.getPixel(15, 15));
        assertEquals(Color.TRANSPARENT, plain.getPixel(5, 5));
        Scene.put(text, "textOutline", 6);
        store.save(folder, scene);
        Bitmap outlined = SceneRenderer.render(folder, store.load(folder), false);
        assertFalse(plain.sameAs(outlined));
        Scene.put(text, "textShadow", 12);
        Bitmap shadowed = SceneRenderer.render(folder, scene, false);
        assertFalse(outlined.sameAs(shadowed));
        plain.recycle();
        outlined.recycle();
        shadowed.recycle();
    }

    @Test public void vignetteDarkensCornersAndHueChangesColorWithoutChangingAlpha() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Adjust", 100, 100);
        JSONObject photo = Scene.layer("image", "Photo", 0, 0, 100, 100);
        Scene.put(photo, "asset", asset(store, folder, Color.RED).getName());
        scene.layers().put(photo);
        Scene.put(photo, "vignette", 1);
        Bitmap darkened = SceneRenderer.render(folder, scene, false);
        assertEquals(Color.RED, darkened.getPixel(50, 50));
        assertTrue(Color.red(darkened.getPixel(2, 2)) < 120);
        assertEquals(255, Color.alpha(darkened.getPixel(2, 2)));
        darkened.recycle();
        photo.remove("vignette");
        Scene.put(photo, "hue", 120);
        store.save(folder, scene);
        Bitmap shifted = SceneRenderer.render(folder, store.load(folder), false);
        assertTrue(Color.green(shifted.getPixel(50, 50)) > Color.red(shifted.getPixel(50, 50)));
        assertEquals(255, Color.alpha(shifted.getPixel(50, 50)));
        shifted.recycle();
    }

    @Test public void perspectiveAndSkewRenderSavedPhotoAsDifferentQuads() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Warp", 100, 100);
        JSONObject photo = Scene.layer("image", "Source", 0, 0, 100, 100);
        Scene.put(photo, "asset", asset(store, folder, Color.MAGENTA).getName());
        scene.layers().put(photo);
        Scene.put(photo, "perspective", .3);
        store.save(folder, scene);
        Bitmap keystone = SceneRenderer.render(folder, store.load(folder), false);
        assertEquals(Color.TRANSPARENT, keystone.getPixel(10, 10));
        assertEquals(Color.MAGENTA, keystone.getPixel(10, 95));
        assertEquals(Color.TRANSPARENT, keystone.getPixel(90, 10));
        keystone.recycle();
        photo.remove("perspective");
        Scene.put(photo, "skewX", .3);
        Bitmap skewed = SceneRenderer.render(folder, scene, false);
        assertEquals(Color.TRANSPARENT, skewed.getPixel(10, 10));
        assertEquals(Color.MAGENTA, skewed.getPixel(90, 10));
        assertEquals(Color.TRANSPARENT, skewed.getPixel(90, 95));
        skewed.recycle();
    }

    @Test public void pdfRoundTripPreservesImageAndChecksPageNumber() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        File red = asset(store, folder, Color.RED);
        File green = asset(store, folder, Color.GREEN);
        File pdf = new File(folder, "test.pdf");
        File page = new File(folder, "page.png");
        PdfTools.write(java.util.Arrays.asList(red, green), pdf);
        PdfTools.renderPage(pdf, 2, page);
        Bitmap bitmap = android.graphics.BitmapFactory.decodeFile(page.getPath());
        assertNotNull(bitmap);
        assertEquals(24, bitmap.getWidth());
        assertTrue(Color.green(bitmap.getPixel(10, 10)) > 235);
        assertTrue(Color.red(bitmap.getPixel(10, 10)) < 20);
        bitmap.recycle();
        assertThrows(java.io.IOException.class, () -> PdfTools.renderPage(pdf, 3, page));
    }

    @Test public void colorKeyPreservesUnrelatedPixelsAndSoftensTolerantEdges() {
        Bitmap image = Bitmap.createBitmap(new int[]{Color.GREEN, Color.rgb(0, 230, 20), Color.RED},
                3, 1, Bitmap.Config.ARGB_8888);
        Bitmap mask = ColorKey.mask(image, Color.GREEN, 25);
        try {
            assertEquals(0, Color.alpha(mask.getPixel(0, 0)));
            int edgeAlpha = Color.alpha(mask.getPixel(1, 0));
            assertTrue(edgeAlpha > 0 && edgeAlpha < 255);
            assertEquals(255, Color.alpha(mask.getPixel(2, 0)));
            assertEquals(Color.GREEN, image.getPixel(0, 0));
        } finally {
            image.recycle();
            mask.recycle();
        }
    }

    @Test public void collageFrameCropUsesIndependentZoomAndPan() {
        Bitmap image = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888);
        try {
            JSONObject layer = Scene.layer("image", "Frame", 0, 0, 100, 100);
            android.graphics.RectF bounds = new android.graphics.RectF(0, 0, 100, 100);
            assertEquals(new android.graphics.Rect(100, 0, 300, 200),
                    SceneRenderer.coverSource(image, bounds, layer));
            Scene.put(layer, "frameZoom", 2);
            Scene.put(layer, "frameX", 1);
            Scene.put(layer, "frameY", -1);
            assertEquals(new android.graphics.Rect(300, 0, 400, 100),
                    SceneRenderer.coverSource(image, bounds, layer));
        } finally {
            image.recycle();
        }
    }

    @Test public void snappingUsesRotatedVisibleBoundsAndCanvasCenter() {
        JSONObject layer = Scene.layer("image", "Image", 10, 20, 100, 50);
        Scene.put(layer, "angle", 90);
        android.graphics.RectF visual = EditorCanvas.visualBounds(layer);
        assertEquals(35, visual.left, .001);
        assertEquals(-5, visual.top, .001);
        assertEquals(5, EditorCanvas.snap(visual.top, visual.bottom, 200, 6), .001);
        assertEquals(0, EditorCanvas.snap(visual.left, visual.right, 200, 6), .001);
        assertEquals(3, EditorCanvas.snap(43, 51, 100, 6), .001);
    }

    @Test public void circleCropAndDifferenceBlendKeepTransparentCorners() throws Exception {
        org.junit.Assume.assumeTrue(Build.VERSION.SDK_INT >= 29);
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Circle", 100, 100);
        Scene.put(scene.data, "canvasShape", "ellipse");
        JSONObject base = StudioLayout.shape("Background", "rectangle", 0, 0, 100, 100, Color.RED);
        JSONObject photo = Scene.layer("image", "Image", 0, 0, 100, 100);
        Scene.put(photo, "asset", asset(store, folder, Color.GREEN).getName());
        Scene.put(photo, "blend", "difference");
        scene.layers().put(base);
        scene.layers().put(photo);
        store.save(folder, scene);
        Bitmap output = SceneRenderer.render(folder, store.load(folder), false);
        assertEquals(Color.YELLOW, output.getPixel(50, 50));
        assertEquals(Color.TRANSPARENT, output.getPixel(1, 1));
        output.recycle();
    }

    @Test public void quickImageResizesAndConvertsWithoutOverwritingOriginal() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File source = File.createTempFile("quick-source", ".png", context.getCacheDir());
        File destination = File.createTempFile("quick-target", ".jpg", context.getCacheDir());
        try {
            Bitmap original = Bitmap.createBitmap(160, 80, Bitmap.Config.ARGB_8888);
            original.eraseColor(Color.RED);
            try (java.io.OutputStream stream = new java.io.FileOutputStream(source)) {
                assertTrue(original.compress(Bitmap.CompressFormat.PNG, 100, stream));
            } finally {
                original.recycle();
            }
            byte[] originalBytes = java.nio.file.Files.readAllBytes(source.toPath());
            QuickImage.encode(source, destination, "image/jpeg", 48, 70);
            Bitmap decoded = android.graphics.BitmapFactory.decodeFile(destination.getPath());
            assertNotNull(decoded);
            assertEquals(48, decoded.getWidth());
            assertEquals(24, decoded.getHeight());
            assertTrue(Color.red(decoded.getPixel(14, 12)) > 235);
            decoded.recycle();
            assertArrayEquals(originalBytes, java.nio.file.Files.readAllBytes(source.toPath()));
            assertThrows(java.io.IOException.class, () -> QuickImage.encode(source, destination, "image/jpeg", 0, 70));
        } finally {
            source.delete();
            destination.delete();
        }
    }

    @Test public void lassoCanEraseInsideOrKeepInsideWithoutChangingPhoto() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Lasso", 100, 100);
        JSONObject photo = Scene.layer("image", "Original", 0, 0, 100, 100);
        Scene.put(photo, "asset", asset(store, folder, Color.BLUE).getName());
        scene.layers().put(photo);
        org.json.JSONArray path = new org.json.JSONArray("[0.2,0.2,0.8,0.2,0.8,0.8,0.2,0.8]");
        PhotoMask.add(scene, 0, path, false, true, false, .045f);
        Bitmap cut = SceneRenderer.render(folder, scene, false);
        assertEquals(Color.TRANSPARENT, cut.getPixel(50, 50));
        assertEquals(Color.BLUE, cut.getPixel(5, 5));
        cut.recycle();
        photo.remove("mask");
        PhotoMask.add(scene, 0, path, false, true, true, .045f);
        store.save(folder, scene);
        Bitmap kept = SceneRenderer.render(folder, store.load(folder), false);
        assertEquals(Color.BLUE, kept.getPixel(50, 50));
        assertEquals(Color.TRANSPARENT, kept.getPixel(5, 5));
        kept.recycle();
    }

    @Test public void sizedExportAndFilterIntensityPreservePixelContract() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Sized", 24, 24);
        JSONObject photo = Scene.layer("image", "Source", 0, 0, 12, 12);
        Scene.put(photo, "asset", asset(store, folder, Color.rgb(40, 60, 80)).getName());
        Scene.put(photo, "filter", "invert");
        Scene.put(photo, "filterIntensity", .5);
        scene.layers().put(photo);
        store.save(folder, scene);
        Bitmap output = SceneRenderer.render(folder, store.load(folder), false, 48, 36);
        assertEquals(48, output.getWidth());
        assertEquals(36, output.getHeight());
        assertEquals(Color.TRANSPARENT, output.getPixel(40, 30));
        int pixel = output.getPixel(10, 10);
        assertTrue(Math.abs(Color.red(pixel) - 128) <= 1);
        assertTrue(Math.abs(Color.green(pixel) - 128) <= 1);
        assertTrue(Math.abs(Color.blue(pixel) - 128) <= 1);
        assertEquals(255, Color.alpha(pixel));
        output.recycle();
        assertThrows(java.io.IOException.class, () -> SceneRenderer.render(folder, scene, false, 4097, 36));
    }

    @Test public void installedModelRunsLocalInferenceAndProducesAReopenableMask() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        android.content.res.AssetManager fixtures = instrumentation.getContext().getAssets();
        org.junit.Assume.assumeTrue(java.util.Arrays.asList(fixtures.list("")).contains("pphumanseg.onnx"));
        File model = File.createTempFile("fixture", ".onnx", context.getCacheDir());
        Bitmap photo = null, mask = null;
        try {
            try (java.io.InputStream input = fixtures.open("pphumanseg.onnx")) {
                PersonSegmentation.install(model, input);
            }
            assertThrows(java.io.IOException.class, () -> PersonSegmentation.install(model,
                    new java.io.ByteArrayInputStream(new byte[]{1, 2, 3})));
            assertEquals(PersonSegmentation.MODEL_SIZE, model.length());
            try (java.io.InputStream input = fixtures.open("astronaut.png")) {
                photo = android.graphics.BitmapFactory.decodeStream(input);
            }
            assertNotNull(photo);
            long begin = android.os.SystemClock.elapsedRealtime();
            mask = PersonSegmentation.mask(model, photo);
            assertEquals(192, mask.getWidth());
            int foreground = 0;
            for (int y = 0; y < 192; y++) {
                for (int x = 0; x < 192; x++) {
                    if (Color.alpha(mask.getPixel(x, y)) != 0) foreground++;
                }
            }
            assertTrue(foreground > 2_000 && foreground < 34_000);
            android.util.Log.i("KPSegTest", "session_load_and_inference_ms="
                    + (android.os.SystemClock.elapsedRealtime() - begin) + " foreground_pixels=" + foreground);

            ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
            File folder = store.create();
            File original;
            try (java.io.InputStream input = fixtures.open("astronaut.png")) {
                original = store.importAsset(folder, input);
            }
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            assertTrue(mask.compress(Bitmap.CompressFormat.PNG, 100, bytes));
            File maskAsset = store.importAsset(folder, new java.io.ByteArrayInputStream(bytes.toByteArray()));
            Scene scene = Scene.create("Local mask", 192, 192);
            JSONObject layer = Scene.layer("image", "Portrait", 0, 0, 192, 192);
            Scene.put(layer, "asset", original.getName());
            Scene.put(layer, "personMask", maskAsset.getName());
            scene.layers().put(layer);
            store.save(folder, scene);
            Bitmap rendered = SceneRenderer.render(folder, store.load(folder), false);
            int outputForeground = 0;
            for (int y = 0; y < 192; y++) {
                for (int x = 0; x < 192; x++) {
                    if (Color.alpha(rendered.getPixel(x, y)) != 0) outputForeground++;
                }
            }
            assertEquals(foreground, outputForeground);
            rendered.recycle();
        } finally {
            if (photo != null) photo.recycle();
            if (mask != null) mask.recycle();
            model.delete();
        }
    }

    @Test public void keyframeTrimProducesPlayableVideoWithAudio() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        File input = File.createTempFile("trim-input", ".mp4", context.getCacheDir());
        File output = File.createTempFile("trim-output", ".mp4", context.getCacheDir());
        try {
            try (java.io.InputStream fixture = instrumentation.getContext().getAssets().open("trim-fixture.mp4");
                 java.io.OutputStream file = new java.io.FileOutputStream(input)) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = fixture.read(buffer)) != -1) file.write(buffer, 0, read);
            }
            File still = File.createTempFile("trim-still", ".png", context.getCacheDir());
            try {
                VideoTrim.thumbnail(context, android.net.Uri.fromFile(input), still, 500_000);
                Bitmap frame = android.graphics.BitmapFactory.decodeFile(still.getPath());
                assertNotNull(frame);
                assertEquals(128, frame.getWidth());
                assertEquals(96, frame.getHeight());
                frame.recycle();
            } finally {
                still.delete();
            }
            File muted = File.createTempFile("trim-muted", ".mp4", context.getCacheDir());
            try {
                VideoTrim.write(context, android.net.Uri.fromFile(input), muted,
                        450_000, 2_200_000, false, 90, () -> false);
                android.media.MediaExtractor tracks = new android.media.MediaExtractor();
                try {
                    tracks.setDataSource(muted.getPath());
                    assertEquals(1, tracks.getTrackCount());
                    assertEquals("video/avc", tracks.getTrackFormat(0).getString(android.media.MediaFormat.KEY_MIME));
                    assertEquals(90, tracks.getTrackFormat(0).getInteger(android.media.MediaFormat.KEY_ROTATION));
                } finally {
                    tracks.release();
                }
            } finally {
                muted.delete();
            }
            File joined = File.createTempFile("video-joined", ".mp4", context.getCacheDir());
            try {
                android.net.Uri clip = android.net.Uri.fromFile(input);
                VideoJoin.write(context, java.util.Arrays.asList(clip, clip), joined, true, () -> false);
                android.media.MediaMetadataRetriever joinedMetadata = new android.media.MediaMetadataRetriever();
                try {
                    joinedMetadata.setDataSource(joined.getPath());
                    int joinedDuration = Integer.parseInt(joinedMetadata.extractMetadata(
                            android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
                    assertTrue(joinedDuration >= 5_900 && joinedDuration <= 6_150);
                    assertEquals("yes", joinedMetadata.extractMetadata(
                            android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
                    Bitmap secondClip = joinedMetadata.getFrameAtTime(4_000_000);
                    assertNotNull(secondClip);
                    secondClip.recycle();
                } finally {
                    joinedMetadata.release();
                }
            } finally {
                joined.delete();
            }
            long start = VideoTrim.write(context, android.net.Uri.fromFile(input), output,
                    450_000, 2_200_000, () -> false);
            assertEquals(1_000_000, start);
            android.media.MediaMetadataRetriever metadata = new android.media.MediaMetadataRetriever();
            try {
                metadata.setDataSource(output.getPath());
                assertEquals("yes", metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
                int duration = Integer.parseInt(metadata.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
                assertTrue(duration >= 1_000 && duration < 1_400);
                Bitmap decoded = metadata.getFrameAtTime(0);
                assertNotNull(decoded);
                assertEquals(128, decoded.getWidth());
                assertEquals(96, decoded.getHeight());
                decoded.recycle();
            } finally {
                metadata.release();
            }
        } finally {
            input.delete();
            output.delete();
        }
    }

    @Test public void collageCellsAndTemplatesSurviveProjectReopen() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene collage = Scene.create("Grid", StudioLayout.COLLAGE_SIZE, StudioLayout.COLLAGE_SIZE);
        for (int i = 0; i < 3; i++) {
            android.graphics.RectF cell = StudioLayout.cell(i, 3, false);
            JSONObject photo = Scene.layer("image", "Photo " + i, cell.left, cell.top, cell.width(), cell.height());
            Scene.put(photo, "asset", asset(store, folder, i == 0 ? Color.RED : Color.BLUE).getName());
            Scene.put(photo, "cover", true);
            collage.layers().put(photo);
        }
        store.save(folder, collage);
        Bitmap result = SceneRenderer.render(folder, store.load(folder), false);
        assertEquals(Color.RED, result.getPixel(100, 100));
        assertEquals(Color.BLUE, result.getPixel(1100, 100));
        assertEquals(Color.TRANSPARENT, result.getPixel(720, 100));
        result.recycle();
        assertEquals(StudioLayout.cell(0, 2, true).left, StudioLayout.cell(1, 2, true).left, .01);

        Scene story = StudioLayout.template("Story", "Your headline", "Your message", true);
        Scene.put(story.layer(3), "text", "An editable title");
        store.save(folder, story);
        Scene reopened = store.load(folder);
        assertEquals(1920, reopened.height());
        assertEquals("An editable title", reopened.layer(3).optString("text"));
        Bitmap template = SceneRenderer.render(folder, reopened, false);
        assertEquals(0xff152938, template.getPixel(5, 5));
        assertEquals(0xff255958, template.getPixel(500, 420));
        template.recycle();
    }

    @Test public void vectorShapeAndMarkerKeepEditableColorAndAlpha() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Design", 100, 100);
        JSONObject shape = Scene.layer("shape", "Ellipse", 10, 10, 30, 30);
        Scene.put(shape, "shape", "ellipse");
        Scene.put(shape, "color", Color.CYAN);
        scene.layers().put(shape);
        JSONObject marker = Scene.layer("stroke", "Marker", 0, 0, 100, 100);
        Scene.put(marker, "brush", "marker");
        Scene.put(marker, "color", Color.RED);
        Scene.put(marker, "strokeWidth", 10);
        Scene.put(marker, "points", new org.json.JSONArray("[0.2,0.7,0.8,0.7]"));
        scene.layers().put(marker);
        store.save(folder, scene);
        Bitmap result = SceneRenderer.render(folder, store.load(folder), false);
        assertEquals(Color.CYAN, result.getPixel(25, 25));
        assertEquals(Color.TRANSPARENT, result.getPixel(10, 10));
        int stroke = result.getPixel(50, 70);
        assertEquals(255, Color.red(stroke));
        assertTrue(Math.abs(Color.alpha(stroke) - 115) <= 1);
        result.recycle();
    }

    @Test public void exposureProducesExpectedPixelsWithoutChangingSource() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        JSONObject layer = Scene.layer("image", "Fixture", 0, 0, 12, 12);
        Scene.put(layer, "asset", asset(store, folder, Color.rgb(40, 60, 80)).getName());
        Scene scene = Scene.create("Exposure", 12, 12);
        scene.layers().put(layer);
        Scene.put(layer, "exposure", 1);
        store.save(folder, scene);
        Bitmap result = SceneRenderer.render(folder, store.load(folder), false);
        assertEquals(Color.rgb(80, 120, 160), result.getPixel(5, 5));
        result.recycle();
        layer.remove("exposure");
        Bitmap original = SceneRenderer.render(folder, scene, false);
        assertEquals(Color.rgb(40, 60, 80), original.getPixel(5, 5));
        original.recycle();
    }

    @Test public void styledMixedLanguageTextRendersInChosenColorAfterReopen() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File folder = store.create();
        Scene scene = Scene.create("Typography", 300, 100);
        JSONObject layer = Scene.layer("text", "Text", 0, 0, 300, 100);
        Scene.put(layer, "text", "မြန်မာ • น้ำ • Art");
        Scene.put(layer, "color", Color.GREEN);
        Scene.put(layer, "fontSize", 26);
        Scene.put(layer, "fontStyle", 1);
        Scene.put(layer, "alignment", "start");
        scene.layers().put(layer);
        store.save(folder, scene);
        Bitmap bitmap = SceneRenderer.render(folder, store.load(folder), false);
        int colored = 0;
        for (int y = 0; y < 75; y++) {
            for (int x = 0; x < 240; x++) {
                int pixel = bitmap.getPixel(x, y);
                if (Color.alpha(pixel) > 200 && Color.green(pixel) > 180) colored++;
            }
        }
        assertTrue(colored > 100);
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(299, 99));
        bitmap.recycle();
    }

    @Test public void resizeHandleKeepsRotatedOppositeCornerAnchored() {
        android.graphics.RectF original = new android.graphics.RectF(10, 20, 110, 70);
        android.graphics.RectF resized = EditorCanvas.scaleFromCorner(original, 3, 90, -50, 100);
        assertEquals(200, resized.width(), .001);
        assertEquals(100, resized.height(), .001);
        assertEquals(35, resized.centerX(), .001);
        assertEquals(95, resized.centerY(), .001);
        JSONObject text = Scene.layer("text", "Text", 10, 20, 100, 50);
        Scene.put(text, "fontSize", 16);
        EditorCanvas.resizeLayer(text, resized);
        assertEquals(32, Scene.value(text, "fontSize", 0), .001);
    }

    @Test public void freeCropHandlesKeepRectWithinCanvasAndCancelRestoresSelection() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.runOnMainSync(() -> {
            EditorCanvas preview = new EditorCanvas(instrumentation.getTargetContext(), null);
            preview.layout(0, 0, 400, 400);
            preview.show(Scene.create("Crop", 100, 100), java.util.Collections.emptyMap(), -1);
            preview.setCrop(new android.graphics.RectF(0, 0, 100, 100));
            touch(preview, android.view.MotionEvent.ACTION_DOWN, 10, 10);
            touch(preview, android.view.MotionEvent.ACTION_MOVE, 86, 124);
            touch(preview, android.view.MotionEvent.ACTION_UP, 86, 124);
            assertEquals(20, preview.cropBounds().left, .01);
            assertEquals(30, preview.cropBounds().top, .01);
            touch(preview, android.view.MotionEvent.ACTION_DOWN, 390, 390);
            touch(preview, android.view.MotionEvent.ACTION_MOVE, 130, 140);
            touch(preview, android.view.MotionEvent.ACTION_CANCEL, 130, 140);
            assertEquals(100, preview.cropBounds().right, .01);
            assertEquals(100, preview.cropBounds().bottom, .01);
        });
    }

    private static void touch(View view, int action, float x, float y) {
        android.view.MotionEvent event = android.view.MotionEvent.obtain(0, 0, action, x, y, 0);
        try {
            assertTrue(view.onTouchEvent(event));
        } finally {
            event.recycle();
        }
    }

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
        int visible = store.list(false).length;
        assertThrows(java.io.IOException.class, () ->
                ProjectBundle.read(store, new ByteArrayInputStream(malformed.toByteArray())));
        assertEquals(visible, store.list(false).length);
        assertFalse(new File(restored.getParentFile(), "fixture.image").exists());
    }

    @Test public void duplicatedProjectKeepsAssetsAndCanBeTrashedAndRestored() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File original = store.create();
        Scene scene = Scene.create("Original", 12, 12);
        JSONObject photo = Scene.layer("image", "Photo", 0, 0, 12, 12);
        Scene.put(photo, "asset", asset(store, original, Color.CYAN).getName());
        scene.layers().put(photo);
        store.save(original, scene);

        Scene copy = scene.copy();
        Scene.put(copy.data, "title", "Copy");
        File duplicate = store.duplicate(original, copy);
        assertNotEquals(original, duplicate);
        assertEquals("Original", store.load(original).data.optString("title"));
        assertEquals("Copy", store.load(duplicate).data.optString("title"));
        store.trash(duplicate);
        assertEquals(1, store.list(false).length);
        assertEquals(1, store.list(true).length);
        assertEquals(duplicate, store.restore(store.list(true)[0]));
        Bitmap reopened = SceneRenderer.render(duplicate, store.load(duplicate), false);
        assertEquals(Color.CYAN, reopened.getPixel(6, 6));
        reopened.recycle();
        store.trash(duplicate);
        store.deleteTrashed(store.list(true)[0]);
        assertEquals(1, store.list(false).length);
        assertEquals(0, store.list(true).length);
    }

    @Test public void cutoutStrokesSurviveReopenAndRestorePixels() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        File directory = store.create();
        Scene scene = Scene.create("Mask", 80, 80);
        JSONObject photo = Scene.layer("image", "Photo", 0, 0, 80, 80);
        Scene.put(photo, "asset", asset(store, directory, Color.RED).getName());
        scene.layers().put(photo);
        org.json.JSONArray dab = new org.json.JSONArray("[0.50625,0.50625]");
        PhotoMask.add(scene, 0, dab, false);
        store.save(directory, scene);
        Scene reopened = store.load(directory);
        Bitmap cutout = SceneRenderer.render(directory, reopened, false);
        assertEquals(Color.TRANSPARENT, cutout.getPixel(40, 40));
        assertEquals(Color.RED, cutout.getPixel(10, 10));
        cutout.recycle();

        PhotoMask.add(reopened, 0, dab, true);
        Bitmap restored = SceneRenderer.render(directory, reopened, false);
        assertEquals(Color.RED, restored.getPixel(40, 40));
        restored.recycle();
    }

    @Test public void createBlankAndReopenFromActivity() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        assertTrue(context.getSharedPreferences(MainActivity.class.getSimpleName(), Context.MODE_PRIVATE)
                .edit().clear().commit());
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

    @Test public void exportSyntheticTwoAndTwelveMegapixelScenes() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ProjectStore store = new ProjectStore(new File(context.getCacheDir(), "test-" + System.nanoTime()));
        int[][] dimensions = {{1920, 1080}, {4000, 3000}};
        for (int[] size : dimensions) {
            int width = size[0], height = size[1];
            File directory = store.create();
            Bitmap primary = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            primary.eraseColor(Color.BLUE);
            File original = new File(context.getCacheDir(), "fixture-" + System.nanoTime() + ".png");
            try (java.io.OutputStream output = new java.io.FileOutputStream(original)) {
                assertTrue(primary.compress(Bitmap.CompressFormat.PNG, 100, output));
            } finally {
                primary.recycle();
            }
            File image;
            try (java.io.InputStream input = new java.io.FileInputStream(original)) {
                image = store.importAsset(directory, input);
            } finally {
                assertTrue(original.delete());
            }

            Scene scene = Scene.create("Synthetic scene", width, height);
            JSONObject background = Scene.layer("image", "Background", 0, 0, width, height);
            Scene.put(background, "asset", image.getName());
            scene.layers().put(background);
            JSONObject square = Scene.layer("image", "Overlay", 0, 0, 64, 64);
            Scene.put(square, "asset", asset(store, directory, Color.GREEN).getName());
            scene.layers().put(square);

            long before = android.os.SystemClock.elapsedRealtime();
            Bitmap result = SceneRenderer.render(directory, scene, false);
            File encoded = new File(context.getCacheDir(), "export-" + System.nanoTime() + ".png");
            try {
                assertEquals(width, result.getWidth());
                assertEquals(height, result.getHeight());
                assertEquals(Color.GREEN, result.getPixel(25, 25));
                assertEquals(Color.BLUE, result.getPixel(width - 1, height - 1));
                try (java.io.OutputStream output = new java.io.FileOutputStream(encoded)) {
                    assertTrue(result.compress(Bitmap.CompressFormat.PNG, 100, output));
                }
                android.util.Log.i("KPExportTest", width + "x" + height
                        + " render+PNG_ms=" + (android.os.SystemClock.elapsedRealtime() - before)
                        + " size_bytes=" + encoded.length());
            } finally {
                result.recycle();
                assertTrue(encoded.delete());
            }
        }
    }

    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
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
                try (android.os.ParcelFileDescriptor command = instrumentation.getUiAutomation()
                        .executeShellCommand("screencap -p /data/local/tmp/kp-editor.png");
                     java.io.InputStream outputStream = new android.os.ParcelFileDescriptor.AutoCloseInputStream(command)) {
                    while (outputStream.read() != -1) {
                        // Wait for the shell command to finish.
                    }
                }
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
