package com.kp.artstudio;

import static org.junit.Assert.assertEquals;

import org.json.JSONObject;
import org.junit.Test;

public class SceneRendererTest {
    @Test public void normalizedIntensityUsesCanonicalFieldAtEndpoints() throws Exception {
        JSONObject layer = new JSONObject();
        layer.put("filterIntensity", 0.0);
        assertEquals(0f, SceneRenderer.normalizedIntensity(layer), 0.0001f);
        layer.put("filterIntensity", 0.5);
        assertEquals(0.5f, SceneRenderer.normalizedIntensity(layer), 0.0001f);
        layer.put("filterIntensity", 1.0);
        assertEquals(1f, SceneRenderer.normalizedIntensity(layer), 0.0001f);
    }

    @Test public void normalizedIntensityReadsLegacyCreativeValuesWithoutOverridingCanonical() throws Exception {
        JSONObject legacy = new JSONObject();
        legacy.put("effectIntensity", 50);
        assertEquals(0.5f, SceneRenderer.normalizedIntensity(legacy), 0.0001f);

        legacy.put("filterIntensity", 0.25);
        assertEquals(0.25f, SceneRenderer.normalizedIntensity(legacy), 0.0001f);
    }

    @Test public void normalizedIntensityClampsMalformedValues() throws Exception {
        JSONObject layer = new JSONObject();
        layer.put("filterIntensity", -4);
        assertEquals(0f, SceneRenderer.normalizedIntensity(layer), 0.0001f);
        layer.put("filterIntensity", 140);
        assertEquals(1f, SceneRenderer.normalizedIntensity(layer), 0.0001f);
    }
}
