package com.kp.artstudio.creative.color;
import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;
public class SpatialColorTest {
 @Test public void blurIgnoresInvisibleRgbAndRetainsAlpha(){
 int[] src={0x00ff0000,0x8000ff00,0x000000ff};int[] dst=src.clone();
 SpatialColor.blur(src,dst,3,1,1);
 assertArrayEquals(new int[]{0x00ff0000,0x8000ff00,0x000000ff},dst);
 }
 @Test public void blurAveragesOpaquePixels(){
 int[] src={0xff000000,0xffffffff,0xff000000};int[] dst=src.clone();
 SpatialColor.blur(src,dst,3,1,1);
 assertArrayEquals(new int[]{0xff555555,0xff555555,0xff555555},dst);
 }
 @Test public void denoiseReducesSmallNoiseButNotStrongEdge() throws Exception{
 int[] p={0xff606060,0x80686868,0xff606060,0xffffffff};
 JSONObject j=new JSONObject("{\"denoise\":1}");
 assertTrue(ColorMath.needsPixelPipeline(j));
 ColorMath.applyExtendedPipeline(p,4,1,j,false);
 assertTrue((p[1]&255)<104);assertEquals(128,p[1]>>>24);assertEquals(0xffffffff,p[3]);
 ColorAdjustmentSpec.resetAll(j);assertFalse(j.has("denoise"));
 }
 @Test public void textureEnhancesSmallDetail() throws Exception{
 int[] p={0xff606060,0xff686868,0xff606060};
 ColorMath.applyExtendedPipeline(p,3,1,new JSONObject("{\"texture\":1}"),false);
 assertTrue((p[1]&255)>104);
 }
}
