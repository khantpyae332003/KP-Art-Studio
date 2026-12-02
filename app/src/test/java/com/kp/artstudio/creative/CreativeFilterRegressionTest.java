package com.kp.artstudio.creative;
import com.kp.artstudio.creative.color.ColorMath;
import com.kp.artstudio.creative.filters.FilterPreset;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class CreativeFilterRegressionTest {
    @Test public void matrixOnlyCustomPresetUsesExtendedPathAndPreservesAlpha() throws Exception {
        float[] m={-1,0,0,0,255, 0,1,0,0,0, 0,0,1,0,0, 0,0,0,1,0};
        FilterPreset preset=new FilterPreset("custom_red","essential","Red invert",false,m,null,"none",0,0);
        JSONObject layer=new JSONObject();
        layer.put("customFilterJson",preset.toJson().toString());
        assertTrue(ColorMath.needsPixelPipeline(layer));
        int[] pixels={0x80204060,0x00204060};
        ColorMath.applyExtendedPipeline(pixels,2,1,layer,false);
        assertArrayEquals(new int[]{0x80df4060,0x00204060},pixels);
        layer.put("filterIntensity",0);
        int[] neutral={0x80204060};
        ColorMath.applyExtendedPipeline(neutral,1,1,layer,false);
        assertEquals(0x80204060,neutral[0]);
    }

    @Test public void invalidBufferDimensionsDoNotMutate() throws Exception {
        int[] pixels={0xff102030,0xff405060};
        JSONObject layer=new JSONObject("{\"brightness\":50}");
        ColorMath.applyExtendedPipeline(pixels,1,1,layer,false);
        ColorMath.applyExtendedPipeline(pixels,Integer.MAX_VALUE,2,layer,false);
        assertArrayEquals(new int[]{0xff102030,0xff405060},pixels);
    }
}
