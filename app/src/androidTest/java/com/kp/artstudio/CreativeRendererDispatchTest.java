package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Collections;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CreativeRendererDispatchTest {
    @Test public void gradientOnlyTextUsesExistingTypographyRenderer() throws Exception {
        Scene scene = Scene.create("text", 240, 100);
        JSONObject layer = Scene.layer("text", "Mixed script", 0, 0, 240, 100);
        layer.put("text", "မြန်မာ Thai ไทย");
        layer.put("fontSize", 32);
        layer.put("color", Color.WHITE);
        layer.put("textGradientStart", Color.RED);
        layer.put("textGradientEnd", Color.BLUE);
        scene.layers().put(layer);
        Bitmap preview = Bitmap.createBitmap(240,100,Bitmap.Config.ARGB_8888);
        Bitmap export = null;
        try {
            SceneRenderer.draw(new Canvas(preview),scene,Collections.emptyMap());
            export = SceneRenderer.render(null,Scene.parse(scene.data.toString()),false);
            int colored = 0;
            for (int y=0;y<100;y++) for(int x=0;x<240;x++) {
                int p=preview.getPixel(x,y);
                if(Color.alpha(p)>180 && Color.green(p)<25 && Color.red(p)+Color.blue(p)>120) colored++;
                assertEquals(p,export.getPixel(x,y));
            }
            assertTrue("Gradient-only layer was rendered as colored glyphs",colored>20);
        } finally { preview.recycle(); if(export!=null)export.recycle(); }
    }

    @Test public void penSymmetryAndZeroOpacityUseExtendedStrokePath() throws Exception {
        Scene scene=Scene.create("brush",100,100);
        JSONObject stroke=Scene.layer("stroke","Pen",0,0,100,100);
        stroke.put("brush","pen");stroke.put("color",Color.RED);stroke.put("strokeWidth",8);
        stroke.put("points",new JSONArray("[0.2,0.2,0.3,0.3]"));
        stroke.put("symmetry","quad");
        scene.layers().put(stroke);
        Bitmap image=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888);
        try {
            SceneRenderer.draw(new Canvas(image),scene,Collections.emptyMap());
            for(int x:new int[]{25,75})for(int y:new int[]{25,75})assertTrue(Color.alpha(image.getPixel(x,y))>0);
            image.eraseColor(Color.TRANSPARENT);
            stroke.put("brushOpacity",0);
            SceneRenderer.draw(new Canvas(image),scene,Collections.emptyMap());
            for(int y=0;y<100;y++)for(int x=0;x<100;x++)assertEquals(Color.TRANSPARENT,image.getPixel(x,y));
        } finally {image.recycle();}
    }
}
