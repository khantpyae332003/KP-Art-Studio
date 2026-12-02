package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.mask.MaskEngine;

import org.junit.Test;

import java.util.Arrays;

public class MaskEngineTest {

    @Test public void createFillsEveryPixel() {
        int[] m = MaskEngine.create(4, 4, 128);
        assertEquals(16, m.length);
        for (int v : m) assertEquals(128, v);
    }

    @Test public void brushPaintsInsideRadiusOnly() {
        int w = 32, h = 32;
        int[] m = MaskEngine.create(w, h, 0);
        MaskEngine.brush(m, w, h, 16, 16, 6, 1f, 255);
        assertEquals("centre painted", 255, m[16 * w + 16]);
        assertEquals("corner untouched", 0, m[0]);
    }

    @Test public void softBrushProducesGradient() {
        int w = 32, h = 32;
        int[] m = MaskEngine.create(w, h, 0);
        MaskEngine.brush(m, w, h, 16, 16, 10, 0f, 255);
        int centre = m[16 * w + 16];
        int edge = m[16 * w + 24];
        assertTrue("centre should be strongest", centre > edge);
        assertTrue("edge should be partial", edge > 0 && edge < 255);
    }

    @Test public void polygonFillsInterior() {
        int w = 20, h = 20;
        int[] m = MaskEngine.create(w, h, 0);
        float[] xs = {4, 16, 16, 4};
        float[] ys = {4, 4, 16, 16};
        MaskEngine.polygon(m, w, h, xs, ys, 255);
        assertEquals("inside", 255, m[10 * w + 10]);
        assertEquals("outside", 0, m[0]);
    }

    @Test public void linearGradientRampsAcrossAxis() {
        int w = 16, h = 4;
        int[] m = MaskEngine.create(w, h, 0);
        MaskEngine.linearGradient(m, w, h, 0, 0, w - 1, 0);
        assertEquals(0, m[0]);
        assertEquals(255, m[w - 1]);
        assertTrue("midpoint partial", m[w / 2] > 100 && m[w / 2] < 160);
    }

    @Test public void radialGradientIsBrightAtCentre() {
        int w = 32, h = 32;
        int[] m = MaskEngine.create(w, h, 0);
        MaskEngine.radialGradient(m, w, h, 16, 16, 12, false);
        assertTrue("centre bright", m[16 * w + 16] > 200);
        assertEquals("corner dark", 0, m[0]);
    }

    @Test public void radialGradientInvertFlipsIt() {
        int w = 32, h = 32;
        int[] m = MaskEngine.create(w, h, 0);
        MaskEngine.radialGradient(m, w, h, 16, 16, 12, true);
        assertTrue("centre now dark", m[16 * w + 16] < 60);
        assertEquals("corner now bright", 255, m[0]);
    }

    @Test public void colorKeySelectsMatchingPixels() {
        int w = 4, h = 1;
        int[] src = {0xffff0000, 0xff00ff00, 0xffff0000, 0xff0000ff};
        int[] m = new int[4];
        MaskEngine.colorKey(src, m, w, h, 0xffff0000, 10);
        assertEquals(255, m[0]);
        assertEquals(0, m[1]);
        assertEquals(255, m[2]);
        assertEquals(0, m[3]);
    }

    @Test public void invertFlipsEveryValue() {
        int[] m = {0, 64, 128, 255};
        MaskEngine.invert(m);
        assertArrayEquals(new int[]{255, 191, 127, 0}, m);
    }

    @Test public void featherSoftensAHardEdge() {
        int w = 32, h = 8;
        int[] m = MaskEngine.create(w, h, 0);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) m[y * w + x] = x < w / 2 ? 255 : 0;
        }
        MaskEngine.feather(m, w, h, 3);
        int nearEdge = m[4 * w + (w / 2)];
        assertTrue("edge should be partial after feather, got " + nearEdge,
                nearEdge > 0 && nearEdge < 255);
    }

    @Test public void dilateGrowsAndErodeShrinks() {
        int w = 16, h = 16;
        int[] m = MaskEngine.create(w, h, 0);
        m[8 * w + 8] = 255;
        int[] grown = m.clone();
        MaskEngine.morph(grown, w, h, 1, true);
        int grownCount = count(grown);
        assertTrue("dilate should grow", grownCount > 1);

        int[] shrunk = m.clone();
        MaskEngine.morph(shrunk, w, h, 1, false);
        assertEquals("erode should remove the lone pixel", 0, count(shrunk));
    }

    private static int count(int[] m) {
        int n = 0;
        for (int v : m) if (v > 0) n++;
        return n;
    }

    @Test public void applyToAlphaMultipliesAlpha() {
        int[] src = {0xffffffff, 0xffffffff};
        int[] mask = {0, 128};
        int[] out = MaskEngine.applyToAlpha(src, mask);
        assertEquals(0, (out[0] >>> 24) & 0xff);
        assertTrue("half alpha", ((out[1] >>> 24) & 0xff) > 120 && ((out[1] >>> 24) & 0xff) < 136);
    }

    @Test public void coverageReportsFraction() {
        int[] m = {255, 255, 0, 0};
        assertEquals(0.5f, MaskEngine.coverage(m), 0.01f);
        assertEquals(0f, MaskEngine.coverage(null), 0.001f);
    }

    @Test public void inpaintFillsHoleFromSurroundings() {
        int w = 16, h = 16;
        int[] src = new int[w * h];
        Arrays.fill(src, 0xff204060);
        int[] mask = new int[w * h];
        for (int y = 6; y < 10; y++) {
            for (int x = 6; x < 10; x++) mask[y * w + x] = 255;
        }
        // Corrupt the hole so we can see the fill.
        for (int y = 6; y < 10; y++) {
            for (int x = 6; x < 10; x++) src[y * w + x] = 0xffffffff;
        }
        int[] out = MaskEngine.inpaint(src, mask, w, h, 60);
        int c = out[8 * w + 8];
        int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
        assertTrue("hole should be filled with surrounding colour, got "
                + r + "," + g + "," + b, Math.abs(r - 0x20) < 40 && Math.abs(b - 0x60) < 40);
    }

    @Test public void cloneStampCopiesPatch() {
        int w = 16, h = 16;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff000000);
        // Source patch is red.
        for (int y = 2; y < 6; y++) {
            for (int x = 2; x < 6; x++) px[y * w + x] = 0xffff0000;
        }
        MaskEngine.cloneStamp(px, w, h, 4, 4, 12, 12, 2, 1f);
        int c = px[12 * w + 12];
        assertTrue("target should be red", ((c >>> 16) & 0xff) > 200);
    }

    @Test public void healBlendsTowardSourceMean() {
        int w = 16, h = 16;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff000000);
        for (int y = 2; y < 6; y++) {
            for (int x = 2; x < 6; x++) px[y * w + x] = 0xff808080;
        }
        MaskEngine.heal(px, w, h, 4, 4, 12, 12, 2, 1f);
        int c = px[12 * w + 12];
        int v = (c >>> 16) & 0xff;
        assertTrue("target should move toward grey, got " + v, v > 60);
    }

    @Test public void blemishFixReplacesOutlierWithMedian() {
        int w = 16, h = 16;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff808080);
        px[8 * w + 8] = 0xffffffff;   // bright blemish
        MaskEngine.blemishFix(px, w, h, 8, 8, 2);
        int v = (px[8 * w + 8] >>> 16) & 0xff;
        assertTrue("blemish should be smoothed to the median, got " + v, v < 200);
    }

    @Test public void malformedInputsAreSafe() {
        MaskEngine.brush(null, 10, 10, 5, 5, 3, 1f, 255);
        MaskEngine.polygon(null, 10, 10, new float[]{0, 1, 2}, new float[]{0, 1, 2}, 255);
        MaskEngine.linearGradient(null, 10, 10, 0, 0, 5, 5);
        MaskEngine.radialGradient(null, 10, 10, 5, 5, 3, false);
        MaskEngine.colorKey(null, null, 10, 10, 0, 10);
        MaskEngine.invert(null);
        MaskEngine.feather(null, 10, 10, 2);
        MaskEngine.morph(null, 10, 10, 2, true);
        MaskEngine.refineEdges(null, null, 10, 10, 2);
        assertTrue(MaskEngine.applyToAlpha(null, null).length == 0);
        assertTrue(MaskEngine.inpaint(null, null, 10, 10, 5).length == 0);
        MaskEngine.cloneStamp(null, 10, 10, 0, 0, 5, 5, 2, 1f);
        MaskEngine.heal(null, 10, 10, 0, 0, 5, 5, 2, 1f);
        MaskEngine.blemishFix(null, 10, 10, 5, 5, 2);
        assertTrue(true);
    }
}
