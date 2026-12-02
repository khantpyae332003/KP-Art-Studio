package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Debug;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.Arrays;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class QualityBenchmarkTest {
    private static long pssKb() {
        Debug.MemoryInfo info = new Debug.MemoryInfo();
        Debug.getMemoryInfo(info);
        return info.getTotalPss();
    }

    private static long percentile(long[] samples, double fraction) {
        long[] sorted = samples.clone();
        Arrays.sort(sorted);
        return sorted[Math.max(0, (int)Math.ceil(sorted.length * fraction) - 1)];
    }

    @Test public void hundredUndoRedoSnapshotsRecordLatencyAndMemory() {
        SceneHistory undo = new SceneHistory(), redo = new SceneHistory();
        Scene scene = Scene.create("History", 1920, 1080);
        JSONObject layer = Scene.layer("text", "Title", 10, 10, 100, 100);
        Scene.put(layer, "text", "မြန်မာ ไทย English");
        scene.layers().put(layer);
        long before = pssKb();
        for (int i = 1; i <= 100; i++) {
            undo.push(scene.data.toString());
            scene = scene.copy();
            Scene.put(scene.layer(0), "x", 10 + i);
        }
        long[] times = new long[200];
        int n = 0;
        for (int i = 99; i >= 0; i--) {
            long begin = SystemClock.elapsedRealtimeNanos();
            redo.push(scene.data.toString());
            scene = undo.pop();
            times[n++] = SystemClock.elapsedRealtimeNanos() - begin;
            assertEquals(10 + i, scene.layer(0).optInt("x"));
        }
        for (int i = 1; i <= 100; i++) {
            long begin = SystemClock.elapsedRealtimeNanos();
            undo.push(scene.data.toString());
            scene = redo.pop();
            times[n++] = SystemClock.elapsedRealtimeNanos() - begin;
            assertEquals(10 + i, scene.layer(0).optInt("x"));
        }
        assertTrue(redo.isEmpty());
        Log.i("KPQuality", "history ops=200 p50_ns=" + percentile(times, .50)
                + " p95_ns=" + percentile(times, .95) + " pss_before_kb=" + before
                + " pss_after_kb=" + pssKb());
    }

    @Test public void repeated1080pAnd4kLayeredPngExports() throws Exception {
        File cache = InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir();
        ProjectStore store = new ProjectStore(new File(cache, "quality-" + System.nanoTime()));
        for (int[] size : new int[][]{{1920,1080},{3840,2160}}) {
            File dir = store.create();
            Scene scene = Scene.create("Quality fixture", size[0], size[1]);
            Bitmap source = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            byte[] png;
            try {
                source.eraseColor(Color.BLUE);
                ByteArrayOutputStream encoded = new ByteArrayOutputStream();
                assertTrue(source.compress(Bitmap.CompressFormat.PNG, 100, encoded));
                png = encoded.toByteArray();
            } finally { source.recycle(); }
            File asset = store.importAsset(dir, new ByteArrayInputStream(png));
            JSONObject photo = Scene.layer("image", "Photo", 0, 0, size[0]/2, size[1]/2);
            Scene.put(photo, "asset", asset.getName());
            scene.layers().put(photo);
            JSONObject shape = Scene.layer("shape", "Overlay", 32, 32, 64, 64);
            Scene.put(shape, "shape", "ellipse");
            Scene.put(shape, "color", Color.GREEN);
            scene.layers().put(shape);
            store.save(dir, scene);
            byte[] original = java.nio.file.Files.readAllBytes(asset.toPath());
            long[] durations = new long[3];
            long before = pssKb(), maxSample = before;
            for (int i = 0; i < durations.length; i++) {
                File output = File.createTempFile("quality-export-", ".png", cache);
                long started = SystemClock.elapsedRealtimeNanos();
                try {
                    Bitmap rendered = SceneRenderer.render(dir, store.load(dir), false);
                    try {
                        assertEquals(Color.GREEN, rendered.getPixel(64,64));
                        assertEquals(Color.TRANSPARENT, rendered.getPixel(size[0]-1,size[1]-1));
                        maxSample = Math.max(maxSample, pssKb());
                        try (OutputStream stream = new FileOutputStream(output)) {
                            assertTrue(rendered.compress(Bitmap.CompressFormat.PNG, 100, stream));
                        }
                    } finally { rendered.recycle(); }
                    durations[i] = SystemClock.elapsedRealtimeNanos() - started;
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(output.getPath(), opts);
                    assertEquals(size[0], opts.outWidth);
                    assertEquals(size[1], opts.outHeight);
                    assertEquals("image/png", opts.outMimeType);
                } finally { assertTrue(output.delete()); }
            }
            assertArrayEquals(original, java.nio.file.Files.readAllBytes(asset.toPath()));
            Log.i("KPQuality", size[0] + "x" + size[1] + " repeats=3 render_png_p50_ns="
                    + percentile(durations, .50) + " render_png_p95_ns=" + percentile(durations, .95)
                    + " pss_before_kb=" + before + " max_observed_pss_kb=" + maxSample
                    + " pss_after_kb=" + pssKb());
        }
    }
}
