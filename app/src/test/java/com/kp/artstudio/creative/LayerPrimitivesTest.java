package com.kp.artstudio.creative;
import com.kp.artstudio.creative.layers.LayerGroups;
import com.kp.artstudio.creative.layers.LayerPixels;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class LayerPrimitivesTest {
 @Test public void groupUndoAndTranslation() throws Exception {
 JSONObject s=new JSONObject("{\"schema\":1,\"layers\":[{\"id\":\"a\",\"x\":2,\"asset\":\"original\"},{\"id\":\"b\",\"x\":4}]}");
 JSONObject g=LayerGroups.group(s,0,1);String id=g.getJSONArray("layers").getJSONObject(0).getString("groupId");
 assertEquals(id,g.getJSONArray("layers").getJSONObject(1).getString("groupId"));
 assertFalse(s.getJSONArray("layers").getJSONObject(0).has("groupId"));
 JSONObject moved=LayerGroups.translate(g,1,5,-3);
 assertEquals(7,moved.getJSONArray("layers").getJSONObject(0).getInt("x"));
 assertEquals(9,moved.getJSONArray("layers").getJSONObject(1).getInt("x"));
 assertEquals("original",moved.getJSONArray("layers").getJSONObject(0).getString("asset"));
 assertFalse(LayerGroups.ungroup(moved,0).getJSONArray("layers").getJSONObject(1).has("groupId"));
 assertEquals(2,g.getJSONArray("layers").getJSONObject(0).getInt("x"));
 }
 @Test public void lockedGroupRejected() throws Exception {
 JSONObject s=new JSONObject("{\"layers\":[{}, {\"locked\":true}]}");
 assertThrows(IllegalArgumentException.class,()->LayerGroups.group(s,0,1));
 }
 @Test public void clipMergeAndAlpha(){
 int[] bottom={0x800000ff,0xff0000ff},top={0x80ff0000,0x00ff0000};
 assertArrayEquals(new int[]{0x40ff0000,0x00ff0000},LayerPixels.clip(top,bottom,2,1));
 assertArrayEquals(new int[]{0xc0aa0055,0xff0000ff},LayerPixels.mergeNormal(bottom,top,2,1,255));
 assertArrayEquals(bottom,LayerPixels.mergeNormal(bottom,top,2,1,0));
 assertEquals(0x80ff0000,top[0]);
 }
 @Test public void adjustmentMaskPreservesAlphaAndSource() throws Exception{
 int[] src={0x80404040,0x80404040,0x00404040};byte[] mask={-1,0,-1};
 int[] out=LayerPixels.adjust(src,3,1,new JSONObject("{\"brightness\":32}"),mask,255);
 assertArrayEquals(new int[]{0x80606060,0x80404040,0x00404040},out);
 assertEquals(0x80404040,src[0]);
 }
}
