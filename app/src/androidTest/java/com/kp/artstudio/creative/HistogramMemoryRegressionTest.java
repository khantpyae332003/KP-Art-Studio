package com.kp.artstudio.creative;
import android.graphics.Bitmap;
import com.kp.artstudio.creative.color.AndroidColorPipeline;
import com.kp.artstudio.creative.color.ColorMath;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class HistogramMemoryRegressionTest {
    @Test public void streamedHistogramAgreesWithFullBuffer() {
        Bitmap b=Bitmap.createBitmap(3,2,Bitmap.Config.ARGB_8888);
        try {
            b.setPixels(new int[]{0xff102030,0xff102030,0x00ffffff,0xffabcdef,0xff000000,0xffabcdef},0,3,0,0,3,2);
            int[] actual=new int[6];b.getPixels(actual,0,3,0,0,3,2);
            int[][] expected=ColorMath.computeHistogram(actual),streamed=AndroidColorPipeline.computeHistogram(b);
            for(int i=0;i<4;i++)assertArrayEquals(expected[i],streamed[i]);
        } finally {b.recycle();}
    }
}
