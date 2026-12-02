package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.color.ColorEngine;

import org.junit.Test;

import java.util.Arrays;

public class ColorEngineTest {

    private static int[] flat(int w, int h, int argb) {
        int[] px = new int[w * h];
        Arrays.fill(px, argb);
        return px;
    }

    private static int[] ramp(int w, int h) {
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = (x * 255) / Math.max(1, w - 1);
                px[y * w + x] = 0xff000000 | (v << 16) | (v << 8) | v;
            }
        }
        return px;
    }

    @Test public void neutralAdjustmentsAreANoOp() {
        int[] px = ramp(16, 16);
        int[] copy = px.clone();
        ColorEngine.apply(px, 16, 16, new ColorEngine.Adjustments());
        assertArrayEquals(copy, px);
    }

    @Test public void exposureBrightensAndPreservesAlpha() {
        int[] px = flat(8, 8, 0xff404040);
        ColorEngine.Adjustments a = new ColorEngine.Adjustments();
        a.exposure = 0.5f;
        ColorEngine.apply(px, 8, 8, a);
        int v = (px[0] >>> 16) & 0xff;
        assertTrue("should brighten, got " + v, v > 0x40);
        assertEquals(0xff, (px[0] >>> 24) & 0xff);
    }

    @Test public void saturationMinusOneProducesGrey() {
        int[] px = flat(4, 4, 0xffcc3311);
        ColorEngine.Adjustments a = new ColorEngine.Adjustments();
        a.saturation = -1f;
        ColorEngine.apply(px, 4, 4, a);
        int r = (px[0] >>> 16) & 0xff, g = (px[0] >>> 8) & 0xff, b = px[0] & 0xff;
        assertTrue("channels should converge: " + r + "," + g + "," + b,
                Math.abs(r - g) <= 2 && Math.abs(g - b) <= 2);
    }

    @Test public void temperatureShiftsRedAndBlueOppositely() {
        int[] warm = flat(4, 4, 0xff808080);
        int[] cool = flat(4, 4, 0xff808080);
        ColorEngine.Adjustments a = new ColorEngine.Adjustments();
        a.temperature = 1f;
        ColorEngine.apply(warm, 4, 4, a);
        a.temperature = -1f;
        ColorEngine.apply(cool, 4, 4, a);
        int wr = (warm[0] >>> 16) & 0xff, wb = warm[0] & 0xff;
        int cr = (cool[0] >>> 16) & 0xff, cb = cool[0] & 0xff;
        assertTrue("warm should be redder", wr > cr);
        assertTrue("cool should be bluer", cb > wb);
    }

    @Test public void curveLutIsMonotoneAndHitsControlPoints() {
        int[][] pts = {{0, 0}, {128, 180}, {255, 255}};
        int[] lut = ColorEngine.buildCurveLut(pts);
        assertEquals(0, lut[0]);
        assertEquals(180, lut[128]);
        assertEquals(255, lut[255]);
        for (int i = 1; i < 256; i++) {
            assertTrue("lut must be monotone at " + i, lut[i] >= lut[i - 1]);
        }
    }

    @Test public void levelsRemapBlackAndWhitePoints() {
        int[] px = ramp(32, 4);
        ColorEngine.applyLevels(px, 64, 192, 1f, 0, 255);
        assertEquals(0, (px[0] >>> 16) & 0xff);          // below inBlack -> 0
        assertEquals(255, (px[31] >>> 16) & 0xff);       // above inWhite -> 255
    }

    @Test public void hslBandShiftsOnlyMatchingHue() {
        // Pure red pixel; a band centred on red should shift it, a band on blue should not.
        int[] red = flat(2, 2, 0xffff0000);
        ColorEngine.HslBand band = new ColorEngine.HslBand(0f, 30f);
        band.hueShift = 120f;
        ColorEngine.applyHslBands(red, new ColorEngine.HslBand[]{band});
        float[] hsv = ColorEngine.rgbToHsv((red[0] >>> 16) & 0xff, (red[0] >>> 8) & 0xff, red[0] & 0xff);
        assertTrue("hue should have moved toward green, got " + hsv[0], hsv[0] > 60 && hsv[0] < 180);

        int[] red2 = flat(2, 2, 0xffff0000);
        ColorEngine.HslBand blue = new ColorEngine.HslBand(220f, 30f);
        blue.hueShift = 120f;
        ColorEngine.applyHslBands(red2, new ColorEngine.HslBand[]{blue});
        assertEquals(0xffff0000, red2[0]);
    }

    @Test public void splitToneTintsShadowsAndHighlightsDifferently() {
        int[] px = new int[]{0xff101010, 0xfff0f0f0};
        ColorEngine.applySplitTone(px, 0xff0000ff, 0.8f, 0xffff8800, 0.8f);
        int shadowB = px[0] & 0xff;
        int shadowR = (px[0] >>> 16) & 0xff;
        int highR = (px[1] >>> 16) & 0xff;
        int highB = px[1] & 0xff;
        assertTrue("shadows should lean blue", shadowB > shadowR);
        assertTrue("highlights should lean warm", highR > highB);
    }

    @Test public void histogramCountsEveryOpaquePixel() {
        int[] px = new int[]{0xff000000, 0xffffffff, 0x00000000, 0xff808080};
        int[] hist = ColorEngine.histogram(px);
        int total = 0;
        for (int v : hist) total += v;
        assertEquals(3, total);   // transparent pixel excluded
        assertEquals(1, hist[0]);
        assertEquals(1, hist[255]);
    }

    @Test public void clippingReportsBothEnds() {
        int[] px = new int[]{0xff000000, 0xffffffff, 0xff808080, 0xff808080};
        float[] c = ColorEngine.clipping(px);
        assertEquals(0.25f, c[0], 0.001f);
        assertEquals(0.25f, c[1], 0.001f);
    }

    @Test public void hsvRoundTripIsStable() {
        float[][] samples = {{255, 0, 0}, {0, 128, 255}, {17, 200, 90}, {255, 255, 255}};
        for (float[] s : samples) {
            float[] hsv = ColorEngine.rgbToHsv(s[0], s[1], s[2]);
            float[] back = ColorEngine.hsvToRgb(hsv[0], hsv[1], hsv[2]);
            for (int k = 0; k < 3; k++) {
                assertEquals("channel " + k + " of " + Arrays.toString(s),
                        s[k], back[k], 1.0f);
            }
        }
    }

    @Test public void vignetteDarkensCornersMoreThanCentre() {
        int[] px = flat(40, 40, 0xff808080);
        ColorEngine.vignette(px, 40, 40, -0.8f);
        int centre = (px[20 * 40 + 20] >>> 16) & 0xff;
        int corner = (px[0] >>> 16) & 0xff;
        assertTrue("corner " + corner + " should be darker than centre " + centre, corner < centre);
    }

    @Test public void grainIsDeterministic() {
        int[] a = flat(16, 16, 0xff808080);
        int[] b = flat(16, 16, 0xff808080);
        ColorEngine.grain(a, 16, 16, 0.5f);
        ColorEngine.grain(b, 16, 16, 0.5f);
        assertArrayEquals(a, b);
        assertFalse(Arrays.equals(a, flat(16, 16, 0xff808080)));
    }

    @Test public void unsharpIncreasesLocalContrast() {
        int w = 32, h = 8;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                px[y * w + x] = x < w / 2 ? 0xff404040 : 0xffc0c0c0;
            }
        }
        int before = Math.abs(((px[4 * w + 15] >>> 16) & 0xff) - ((px[4 * w + 16] >>> 16) & 0xff));
        ColorEngine.unsharp(px, w, h, 1.0f, 2);
        int after = Math.abs(((px[4 * w + 15] >>> 16) & 0xff) - ((px[4 * w + 16] >>> 16) & 0xff));
        assertTrue("edge contrast should increase: " + before + " -> " + after, after > before);
    }

    @Test public void malformedInputIsIgnoredNotCrashed() {
        ColorEngine.Adjustments a = new ColorEngine.Adjustments();
        a.exposure = 1f;
        ColorEngine.apply(null, 10, 10, a);
        ColorEngine.apply(new int[4], 10, 10, a);   // too small for w*h
        ColorEngine.applyCurve(null, new int[][]{{0, 0}, {255, 255}});
        ColorEngine.applyLevels(null, 0, 255, 1f, 0, 255);
        ColorEngine.applyHslBands(null, new ColorEngine.HslBand[]{new ColorEngine.HslBand(0, 30)});
        ColorEngine.applySplitTone(null, 0, 0, 0, 0);
        ColorEngine.vignette(null, 4, 4, 0.5f);
        ColorEngine.grain(null, 4, 4, 0.5f);
        ColorEngine.unsharp(null, 4, 4, 1f, 1);
        // Reaching here without an exception is the assertion.
        assertTrue(true);
    }
}
