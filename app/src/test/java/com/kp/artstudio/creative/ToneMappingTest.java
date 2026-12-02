package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.color.ColorAdjustmentSpec;
import com.kp.artstudio.creative.color.ColorMath;
import com.kp.artstudio.creative.color.ToneMapping;
import org.json.JSONObject;
import org.junit.Test;

public class ToneMappingTest {
    @Test public void neutralAndInterpolation() {
        assertArrayEquals(ToneMapping.identity(), ToneMapping.curve(0, 0, 255, 255));
        assertArrayEquals(ToneMapping.identity(), ToneMapping.levels(0, 255, 1, 0, 255));
        int[] curve = ToneMapping.curve(0, 0, 128, 200, 255, 255);
        assertEquals(100, curve[64]);
        assertEquals(200, curve[128]);
        assertEquals(255, curve[255]);
    }

    @Test public void levelsClipsAndMapsOutputRange() {
        int[] lut = ToneMapping.levels(64, 192, 1, 16, 240);
        assertEquals(16, lut[0]);
        assertEquals(128, lut[128]);
        assertEquals(240, lut[255]);
        assertTrue(ToneMapping.levels(0, 255, 2, 0, 255)[64] > 64);
    }

    @Test public void channelCurvesAndAlphaSurviveJsonRoundTrip() throws Exception {
        JSONObject layer = new JSONObject("{\"rgbCurves\":{\"red\":[0,0,128,200,255,255]}}");
        layer = new JSONObject(layer.toString());
        assertTrue(ColorMath.needsPixelPipeline(layer));
        int[] pixels = {0x80804020, 0x00123456};
        ColorMath.applyExtendedPipeline(pixels, 2, 1, layer, false);
        assertArrayEquals(new int[]{0x80c84020, 0x00123456}, pixels);
        ColorAdjustmentSpec.resetAll(layer);
        assertFalse(layer.has("rgbCurves"));
        assertFalse(ColorMath.needsPixelPipeline(layer));
    }

    @Test public void levelsAndMasterComposeBeforeChannels() throws Exception {
        JSONObject layer = new JSONObject("{\"levels\":[0,255,1,64,192],"
                + "\"rgbCurves\":{\"master\":[0,255,255,0],\"blue\":[0,0,255,0]}}");
        int[] pixels = {0xff000000};
        ColorMath.applyExtendedPipeline(pixels, 1, 1, layer, false);
        assertEquals(0xffbfbf00, pixels[0]);
        ColorAdjustmentSpec.resetAll(layer);
        assertFalse(layer.has("levels"));
    }

    @Test public void malformedJsonIsNeutral() throws Exception {
        JSONObject layer = new JSONObject("{\"levels\":[100,100,1,0,255],"
                + "\"rgbCurves\":{\"red\":[0,0,0,100,255,255],\"green\":[0,0,255,999]}}");
        int[] pixels = {0x80907060};
        ColorMath.applyExtendedPipeline(pixels, 1, 1, layer, false);
        assertEquals(0x80907060, pixels[0]);
    }

    @Test public void invalidInputRejectedBeforeWriting() {
        assertThrows(IllegalArgumentException.class, () -> ToneMapping.curve(0, 0, 0, 10, 255, 255));
        assertThrows(IllegalArgumentException.class, () -> ToneMapping.levels(100, 100, 1, 0, 255));
        assertThrows(IllegalArgumentException.class, () -> ToneMapping.levels(0, 255, Double.NaN, 0, 255));
        int[] id = ToneMapping.identity(), invalid = id.clone(), pixels = {0xff123456};
        invalid[3] = 256;
        assertThrows(IllegalArgumentException.class, () -> ToneMapping.apply(pixels, 1, id, invalid, id, id));
        assertEquals(0xff123456, pixels[0]);
    }
}
