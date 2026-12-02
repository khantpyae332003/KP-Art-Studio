package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.effects.EffectEngine;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EffectEngineTest {

    private static int[] gradient(int w, int h) {
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = (x * 255) / Math.max(1, w - 1);
                int g = (y * 255) / Math.max(1, h - 1);
                int b = 128;
                px[y * w + x] = 0xff000000 | (r << 16) | (g << 8) | b;
            }
        }
        return px;
    }

    @Test public void registryHasUniqueIdsAndCoversEveryRequiredEffect() {
        Set<String> ids = new HashSet<>();
        for (EffectEngine.EffectSpec spec : EffectEngine.all()) {
            assertTrue("duplicate effect id " + spec.id, ids.add(spec.id));
            assertFalse(spec.label.isEmpty());
        }
        String[] required = {
                EffectEngine.NATURAL_TONE, EffectEngine.CINEMATIC, EffectEngine.RETRO,
                EffectEngine.PASTEL, EffectEngine.HDR, EffectEngine.NEON,
                EffectEngine.CYBERPUNK, EffectEngine.GLITCH, EffectEngine.SKETCH,
                EffectEngine.PAINTING, EffectEngine.COMIC, EffectEngine.CARTOON,
                EffectEngine.DUOTONE, EffectEngine.GRADIENT, EffectEngine.BLUR,
                EffectEngine.MOTION_BLUR, EffectEngine.BOKEH, EffectEngine.LIGHT_LEAK,
                EffectEngine.CHROMATIC, EffectEngine.HALFTONE, EffectEngine.PIXEL_ART,
                EffectEngine.DISTORTION
        };
        for (String id : required) {
            assertTrue("missing effect " + id, EffectEngine.supports(id));
        }
        assertEquals(22, EffectEngine.all().size());
    }

    @Test public void everyEffectIsDeterministicAndPreservesAlpha() {
        int w = 24, h = 18;
        for (EffectEngine.EffectSpec spec : EffectEngine.all()) {
            int[] a = gradient(w, h);
            int[] b = gradient(w, h);
            EffectEngine.apply(a, w, h, spec.id, 0.8f, null);
            EffectEngine.apply(b, w, h, spec.id, 0.8f, null);
            assertArrayEquals("non-deterministic effect " + spec.id, a, b);
            for (int p : a) {
                assertEquals("alpha changed by " + spec.id, 0xff, (p >>> 24) & 0xff);
            }
        }
    }

    @Test public void zeroIntensityIsANoOpAndFullIntensityChangesPixels() {
        int w = 16, h = 16;
        int[] base = gradient(w, h);
        int[] untouched = base.clone();
        EffectEngine.apply(untouched, w, h, EffectEngine.CINEMATIC, 0f, null);
        assertArrayEquals(base, untouched);

        int[] changed = base.clone();
        EffectEngine.apply(changed, w, h, EffectEngine.CINEMATIC, 1f, null);
        assertFalse("cinematic at full strength should alter pixels",
                Arrays.equals(base, changed));
    }

    @Test public void stackAppliesInOrderAndSkipsUnknownIds() {
        int w = 16, h = 16;
        int[] base = gradient(w, h);

        List<EffectEngine.StackEntry> stack = new ArrayList<>();
        stack.add(new EffectEngine.StackEntry(EffectEngine.RETRO, 0.6f));
        stack.add(new EffectEngine.StackEntry("does_not_exist", 1f));
        stack.add(new EffectEngine.StackEntry(EffectEngine.BLUR, 0.5f));

        int[] stacked = base.clone();
        EffectEngine.applyStack(stacked, w, h, stack);
        assertFalse(Arrays.equals(base, stacked));

        // Same stack without the unknown entry must produce identical output.
        List<EffectEngine.StackEntry> clean = new ArrayList<>();
        clean.add(new EffectEngine.StackEntry(EffectEngine.RETRO, 0.6f));
        clean.add(new EffectEngine.StackEntry(EffectEngine.BLUR, 0.5f));
        int[] expected = base.clone();
        EffectEngine.applyStack(expected, w, h, clean);
        assertArrayEquals(expected, stacked);
    }

    @Test public void duotoneMapsLumaBetweenTheTwoSuppliedColours() {
        int w = 8, h = 8;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff808080); // mid grey
        EffectEngine.apply(px, w, h, EffectEngine.DUOTONE, 1f,
                java.util.Map.of("primary", (double) 0xff000000, "secondary", (double) 0xffffffff));
        int c = px[0];
        int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
        // Mid grey must land near the midpoint of black -> white.
        assertTrue("r=" + r, r > 100 && r < 155);
        assertEquals(r, g);
        assertEquals(r, b);
    }

    @Test public void selectiveMaskBlendsOnlyWhereMaskIsSet() {
        int n = 4;
        int[] original = {0xff000000, 0xff000000, 0xff000000, 0xff000000};
        int[] effected = {0xffffffff, 0xffffffff, 0xffffffff, 0xffffffff};
        int[] mask = {0, 255, 128, 0};
        EffectEngine.blendWithMask(original, effected, mask, n);
        assertEquals(0xff000000, original[0]);          // untouched
        assertEquals(0xffffffff, original[1]);          // fully effected
        int mid = (original[2] >>> 16) & 0xff;
        assertTrue("mid blend should be partial, got " + mid, mid > 100 && mid < 160);
        assertEquals(0xff000000, original[3]);
    }

    @Test public void thumbnailDownscalesAndDoesNotMutateSource() {
        int w = 200, h = 100;
        int[] src = gradient(w, h);
        int[] copy = src.clone();
        int[] thumb = EffectEngine.thumbnail(src, w, h, EffectEngine.NEON, 0.7f, 50);
        assertArrayEquals("source must not be mutated", copy, src);
        assertEquals(50 * 25, thumb.length);
    }

    @Test public void blurActuallySmoothsAHighContrastEdge() {
        int w = 32, h = 8;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                px[y * w + x] = x < w / 2 ? 0xff000000 : 0xffffffff;
            }
        }
        EffectEngine.boxBlur(px, w, h, 4);
        int left = (px[4 * w + 15] >>> 16) & 0xff;
        int right = (px[4 * w + 17] >>> 16) & 0xff;
        assertTrue("edge should be softened, left=" + left, left > 0);
        assertTrue("edge should be softened, right=" + right, right < 255);
    }

    @Test public void normalizeIdRejectsUnknownAndTrimsCase() {
        assertEquals(EffectEngine.NEON, EffectEngine.normalizeId("  NEON "));
        assertEquals("", EffectEngine.normalizeId("nope"));
        assertEquals("", EffectEngine.normalizeId(null));
    }
}
