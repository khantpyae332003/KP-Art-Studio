package com.kp.artstudio.creative;
import com.kp.artstudio.creative.color.ColorMath;
import com.kp.artstudio.creative.color.ColorAdjustmentSpec;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class SelectiveHslTest {
 @Test public void redBandOnlyAndAlpha() throws Exception {
 JSONObject layer=new JSONObject("{\"hslBands\":[[120,0,0],[0,0,0],[0,0,0],[0,0,0],[0,0,0],[0,0,0]]}");
 int[] p={0x80ff0000,0xff0000ff,0xff808080,0x00ff0000};assertTrue(ColorMath.needsPixelPipeline(layer));
 ColorMath.applyExtendedPipeline(p,4,1,layer,false);
 assertArrayEquals(new int[]{0x8000ff00,0xff0000ff,0xff808080,0x00ff0000},p);
 ColorAdjustmentSpec.resetAll(layer);assertFalse(layer.has("hslBands"));
 }
 @Test public void malformedAndNeutral() throws Exception {
 int[] p={0xffaa2233};
 ColorMath.applyExtendedPipeline(p,1,1,new JSONObject("{\"hslBands\":[[999,0,0]]}"),false);
 assertEquals(0xffaa2233,p[0]);
 }
}
