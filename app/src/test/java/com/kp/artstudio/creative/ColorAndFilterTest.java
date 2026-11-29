package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.color.ColorAdjustmentSpec;
import com.kp.artstudio.creative.color.ColorMath;
import com.kp.artstudio.creative.filters.FilterCatalog;
import com.kp.artstudio.creative.filters.FilterPreset;

import org.json.JSONObject;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class ColorAndFilterTest {
    @Test public void neutralPipelineEqualsSourceExactly() {
        int[] src = {
                0x00000000,
                0x80ff8040,
                0xff123456,
                0xffffffff,
                0xff000000
        };
        int[] pixels = src.clone();
        JSONObject layer = new JSONObject();
        ColorMath.applyExtendedPipeline(pixels, 5, 1, layer, false);
        assertArrayEquals(src, pixels);
    }

    @Test public void legacyInvertAtHalfIntensityMatchesExpectedGray() throws Exception {
        int[] pixels = {0xff283c50, 0x00283c50};
        JSONObject layer = new JSONObject();
        layer.put("filter", "invert");
        layer.put("filterIntensity", 0.5);
        ColorMath.applyExtendedPipeline(pixels, 2, 1, layer, false);
        int p = pixels[0];
        assertEquals(255, (p >>> 24) & 0xff);
        assertTrue(Math.abs(((p >>> 16) & 0xff) - 128) <= 1);
        assertTrue(Math.abs(((p >>> 8) & 0xff) - 128) <= 1);
        assertTrue(Math.abs((p & 0xff) - 128) <= 1);
        assertEquals(0x00283c50, pixels[1]);
    }

    @Test public void toneLutIsIdentityAtNeutralAndBoundedUnderExtremes() {
        int[] identity = ColorMath.buildToneLut(0, 0, 0, 0, 1.0, 0);
        for (int i = 0; i < 256; i++) {
            assertEquals(i, identity[i]);
        }
        int[] extreme = ColorMath.buildToneLut(1.0, 1.0, 1.0, -1.0, 2.5, 1.0);
        for (int i = 0; i < 256; i++) {
            assertTrue(extreme[i] >= 0 && extreme[i] <= 255);
        }
    }

    @Test public void grainAndSpatialEffectsAreDeterministicAndPreserveAlpha() throws Exception {
        int w = 16, h = 16;
        int[] src = new int[w * h];
        for (int i = 0; i < src.length; i++) {
            src[i] = (i % 5 == 0) ? 0x00000000 : ((180 << 24) | ((i * 11 & 0xff) << 16) | ((i * 7 & 0xff) << 8) | (i * 3 & 0xff));
        }
        JSONObject layer = new JSONObject();
        layer.put("id", "layer-1");
        layer.put("filter", "duotone_cobalt_peach");
        layer.put("grain", 0.4);
        layer.put("vignette", 0.5);
        layer.put("vibrance", 0.35);

        int[] run1 = src.clone();
        int[] run2 = src.clone();
        ColorMath.applyExtendedPipeline(run1, w, h, layer, false);
        ColorMath.applyExtendedPipeline(run2, w, h, layer, false);
        assertArrayEquals(run1, run2);

        for (int i = 0; i < src.length; i++) {
            assertEquals((src[i] >>> 24) & 0xff, (run1[i] >>> 24) & 0xff);
            if ((src[i] >>> 24) == 0) {
                assertEquals(0, run1[i]);
            }
        }
    }

    @Test public void catalogHasUniqueIdsAndNonLegacyPresets() {
        Set<String> ids = new HashSet<>();
        for (FilterPreset preset : FilterCatalog.all()) {
            assertTrue("Duplicate preset id: " + preset.id, ids.add(preset.id));
        }
        assertTrue(FilterCatalog.nonLegacyCount() >= 25);
        assertEquals("", FilterCatalog.find("non_existent_id").id);
    }

    @Test public void customPresetJsonRoundtripAndValidation() {
        FilterPreset preset = FilterCatalog.find("cinematic_teal_orange");
        String json = preset.toJson().toString();
        FilterPreset parsed = FilterPreset.fromJson(json);
        assertEquals(preset.id, parsed.id);
        assertEquals(preset.label, parsed.label);
        assertEquals(preset.adjustments.size(), parsed.adjustments.size());

        try {
            FilterPreset.fromJson("{\"id\":\"bad\",\"adjustments\":{\"unknown_key\":1}}");
            fail("Expected IllegalArgumentException for unknown adjustment key");
        } catch (IllegalArgumentException expected) {
            // Expected
        }
    }

    @Test public void histogramCountsChannelsAndIgnoresTransparentPixels() {
        int[] pixels = {0xff102030, 0xff102030, 0x00ffffff};
        int[][] hist = ColorMath.computeHistogram(pixels);
        assertEquals(2, hist[0][0x10]);
        assertEquals(2, hist[1][0x20]);
        assertEquals(2, hist[2][0x30]);
        assertEquals(0, hist[0][0xff]);
    }

    @Test public void resetAllClearsBothLegacyAndExtendedKeys() throws Exception {
        JSONObject layer = new JSONObject();
        layer.put("brightness", 25);
        layer.put("vibrance", 0.5);
        layer.put("grain", 0.3);
        layer.put("grainSeed", 42L);
        assertTrue(ColorAdjustmentSpec.hasExtendedAdjustments(layer));
        ColorAdjustmentSpec.resetAll(layer);
        assertFalse(ColorAdjustmentSpec.hasExtendedAdjustments(layer));
        assertFalse(layer.has("brightness"));
        assertFalse(layer.has("grainSeed"));
    }
}
