package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.ai.OfflineAiEngine;

import org.junit.Test;

import java.util.Arrays;

public class OfflineAiEngineTest {

    /** Solid background with a centred square subject. */
    private static int[] subjectOnBackground(int w, int h, int bg, int fg) {
        int[] px = new int[w * h];
        Arrays.fill(px, bg);
        for (int y = h / 4; y < 3 * h / 4; y++) {
            for (int x = w / 4; x < 3 * w / 4; x++) {
                px[y * w + x] = fg;
            }
        }
        return px;
    }

    @Test public void backgroundRemovalClearsBorderAndKeepsSubject() {
        int w = 40, h = 40;
        int[] src = subjectOnBackground(w, h, 0xfff0f0f0, 0xff203040);
        int[] out = OfflineAiEngine.removeBackground(src, w, h, 30, 0);
        assertEquals("corner should be transparent", 0, (out[0] >>> 24) & 0xff);
        assertEquals("subject centre should stay opaque", 0xff, (out[20 * w + 20] >>> 24) & 0xff);
        // Source must not be mutated.
        assertEquals(0xff, (src[0] >>> 24) & 0xff);
    }

    @Test public void backgroundRemovalWithFeatherProducesSoftEdge() {
        int w = 40, h = 40;
        int[] src = subjectOnBackground(w, h, 0xfff0f0f0, 0xff203040);
        int[] out = OfflineAiEngine.removeBackground(src, w, h, 30, 3);
        // Somewhere along the boundary alpha should be partial.
        boolean foundPartial = false;
        for (int y = 0; y < h && !foundPartial; y++) {
            for (int x = 0; x < w; x++) {
                int a = (out[y * w + x] >>> 24) & 0xff;
                if (a > 10 && a < 245) { foundPartial = true; break; }
            }
        }
        assertTrue("feathering should create partial alpha", foundPartial);
    }

    @Test public void autoEnhanceStretchesContrast() {
        int w = 32, h = 32;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) {
            int v = 100 + (i % 40);   // narrow, low-contrast range
            px[i] = 0xff000000 | (v << 16) | (v << 8) | v;
        }
        int[] out = OfflineAiEngine.autoEnhance(px, w, h, 1f);
        int min = 255, max = 0;
        for (int c : out) {
            int v = (c >>> 16) & 0xff;
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        assertTrue("range should widen: " + min + ".." + max, (max - min) > 40);
    }

    @Test public void autoEnhanceAtZeroStrengthIsIdentity() {
        int w = 16, h = 16;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = 0xff336699;
        int[] out = OfflineAiEngine.autoEnhance(px, w, h, 0f);
        assertArrayEquals(px, out);
    }

    @Test public void denoiseReducesNoiseVariance() {
        int w = 32, h = 32;
        int[] px = new int[w * h];
        java.util.Random rnd = new java.util.Random(42);
        for (int i = 0; i < px.length; i++) {
            int v = 128 + rnd.nextInt(41) - 20;
            px[i] = 0xff000000 | (v << 16) | (v << 8) | v;
        }
        double before = variance(px);
        OfflineAiEngine.denoise(px, w, h, 2, 30f);
        double after = variance(px);
        assertTrue("variance should drop: " + before + " -> " + after, after < before);
    }

    private static double variance(int[] px) {
        double mean = 0;
        for (int c : px) mean += (c >>> 16) & 0xff;
        mean /= px.length;
        double v = 0;
        for (int c : px) {
            double d = ((c >>> 16) & 0xff) - mean;
            v += d * d;
        }
        return v / px.length;
    }

    @Test public void restoreReturnsSameSizeAndPreservesAlpha() {
        int w = 24, h = 24;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = 0xff808080;
        int[] out = OfflineAiEngine.restore(px, w, h, 0.7f);
        assertEquals(px.length, out.length);
        for (int c : out) assertEquals(0xff, (c >>> 24) & 0xff);
    }

    @Test public void upscaleDoublesDimensionsAndKeepsColour() {
        int w = 8, h = 8;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xffcc4422);
        int[] out = OfflineAiEngine.upscale(px, w, h, 2);
        assertEquals(16 * 16, out.length);
        int c = out[8 * 16 + 8];
        assertEquals(0xff, (c >>> 24) & 0xff);
        assertTrue("red should survive", ((c >>> 16) & 0xff) > 150);
    }

    @Test public void upscaleFactorIsClamped() {
        int[] px = new int[4 * 4];
        Arrays.fill(px, 0xff000000);
        assertEquals(8 * 8, OfflineAiEngine.upscale(px, 4, 4, 1).length);   // clamped to 2
        assertEquals(16 * 16, OfflineAiEngine.upscale(px, 4, 4, 99).length); // clamped to 4
    }

    @Test public void skinDetectionAcceptsWarmTonesAndRejectsBlue() {
        assertTrue("warm skin tone", OfflineAiEngine.isSkin(220, 170, 140));
        assertTrue("darker skin tone", OfflineAiEngine.isSkin(120, 80, 60));
        assertFalse("blue sky", OfflineAiEngine.isSkin(80, 120, 200));
        assertFalse("grey", OfflineAiEngine.isSkin(128, 128, 128));
    }

    @Test public void smoothSkinOnlyTouchesSkinPixels() {
        int w = 16, h = 16;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = 0xff0000ff;  // pure blue
        int[] copy = px.clone();
        OfflineAiEngine.smoothSkin(px, w, h, 1f);
        assertArrayEquals("non-skin pixels must be untouched", copy, px);
    }

    @Test public void skyDetectionFindsTopBlueRegionOnly() {
        int w = 20, h = 20;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                px[y * w + x] = y < h / 2 ? 0xff88bbee : 0xff335522;  // sky then grass
            }
        }
        int[] mask = OfflineAiEngine.detectSky(px, w, h);
        assertEquals("top should be sky", 255, mask[0]);
        assertEquals("bottom should not be sky", 0, mask[(h - 1) * w]);
    }

    @Test public void documentScanProducesGreyscaleWithWhitePaper() {
        int w = 16, h = 16;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = 0xffd8d0c0;  // off-white paper
        int[] out = OfflineAiEngine.documentScan(px, w, h);
        int c = out[0];
        int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
        assertEquals("must be greyscale", r, g);
        assertEquals(g, b);
        assertTrue("paper should whiten, got " + r, r > 200);
    }

    @Test public void colorizeAddsColourToGrey() {
        int w = 8, h = 8;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff808080);
        int[] out = OfflineAiEngine.colorize(px, w, h, 1f);
        int c = out[0];
        int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
        assertTrue("channels should diverge", Math.abs(r - b) > 3 || Math.abs(r - g) > 3);
    }

    @Test public void percentileFindsHistogramQuantiles() {
        int[] hist = new int[256];
        hist[10] = 50;
        hist[200] = 50;
        assertEquals(10, OfflineAiEngine.percentile(hist, 100, 0.25));
        assertEquals(200, OfflineAiEngine.percentile(hist, 100, 0.75));
        assertEquals(0, OfflineAiEngine.percentile(null, 0, 0.5));
    }

    @Test public void malformedInputsAreSafe() {
        assertTrue(OfflineAiEngine.removeBackground(null, 10, 10, 20, 1).length == 0);
        assertTrue(OfflineAiEngine.autoEnhance(null, 10, 10, 1f).length == 0);
        assertTrue(OfflineAiEngine.restore(null, 10, 10, 1f).length == 0);
        assertTrue(OfflineAiEngine.upscale(null, 10, 10, 2).length == 0);
        assertTrue(OfflineAiEngine.documentScan(null, 10, 10).length == 0);
        assertTrue(OfflineAiEngine.colorize(null, 10, 10, 1f).length == 0);
        OfflineAiEngine.denoise(null, 10, 10, 2, 20f);
        OfflineAiEngine.smoothSkin(null, 10, 10, 1f);
        int[] emptyMask = OfflineAiEngine.detectSky(null, 10, 10);
        assertEquals(100, emptyMask.length);
        for (int v : emptyMask) assertEquals(0, v);
        assertTrue(true);
    }
}
