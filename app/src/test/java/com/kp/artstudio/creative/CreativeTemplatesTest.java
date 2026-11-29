package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.templates.TemplateCatalog;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class CreativeTemplatesTest {
    @Test public void templatesHaveUniqueIdsAndBuildEditableMultiLayerScenes() {
        Set<String> ids = new HashSet<>();
        for (TemplateCatalog.TemplateSpec spec : TemplateCatalog.all()) {
            assertTrue("Duplicate template id: " + spec.id, ids.add(spec.id));
            JSONObject scene = TemplateCatalog.buildSceneJson(spec);
            assertEquals(spec.width, scene.optInt("width"));
            assertEquals(spec.height, scene.optInt("height"));
            JSONArray layers = scene.optJSONArray("layers");
            assertNotNull(layers);
            assertTrue(layers.length() >= 4);
            assertEquals("shape", layers.optJSONObject(0).optString("type"));
            assertEquals("text", layers.optJSONObject(2).optString("type"));
        }
        assertTrue(TemplateCatalog.all().size() >= 14);
    }
}
