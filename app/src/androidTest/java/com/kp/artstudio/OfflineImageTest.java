package com.kp.artstudio;
import android.graphics.Bitmap;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class OfflineImageTest {
    @Test public void denoiseAndUpscaleSyntheticImage() throws Exception {
        Bitmap input=Bitmap.createBitmap(3,3,Bitmap.Config.ARGB_8888);
        Bitmap cleaned=null,scaled=null;
        try {
            input.eraseColor(0xff303030);
            input.setPixel(1,1,0xffffffff);
            cleaned=OfflineImage.process(input,OfflineImage.DENOISE,6,()->false);
            assertEquals(0xff303030,cleaned.getPixel(1,1));
            assertEquals(0xffffffff,input.getPixel(1,1));
            scaled=OfflineImage.process(input,OfflineImage.UPSCALE,6,()->false);
            assertEquals(6,scaled.getWidth()); assertEquals(6,scaled.getHeight());
            assertThrows(java.io.IOException.class,
                    ()->OfflineImage.process(input,OfflineImage.ENHANCE,6,()->true));
        } finally {if(cleaned!=null)cleaned.recycle();if(scaled!=null)scaled.recycle();input.recycle();}
    }
}
