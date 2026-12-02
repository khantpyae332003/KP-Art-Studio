package com.kp.artstudio.creative;
import com.kp.artstudio.creative.selection.MaskRefinement;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class MaskRefinementTest {
    @Test public void agreesWithNaiveReferenceAndPreservesInput() {
        Random random = new Random(97);
        for (int w = 1; w <= 12; w++) for (int h = 1; h <= 10; h++)
            for (int radius = -5; radius <= 5; radius++) {
                byte[] src = new byte[w*h], expected = new byte[w*h];
                random.nextBytes(src);
                byte[] original = src.clone();
                int r = Math.abs(radius);
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                    int v = radius >= 0 ? 0 : 255;
                    for (int yy = Math.max(0,y-r); yy <= Math.min(h-1,y+r); yy++)
                        for (int xx = Math.max(0,x-r); xx <= Math.min(w-1,x+r); xx++) {
                            int p = src[yy*w+xx] & 255;
                            v = radius >= 0 ? Math.max(v,p) : Math.min(v,p);
                        }
                    expected[y*w+x] = (byte)v;
                }
                assertArrayEquals(expected, MaskRefinement.offset(src,w,h,radius));
                assertArrayEquals(original,src);
            }
    }

    @Test public void intersectionAndBounds() {
        assertArrayEquals(new byte[]{0,64,127}, MaskRefinement.intersect(
                new byte[]{-1,64,127},new byte[]{0,-1,-1},3,1));
        assertArrayEquals(new byte[]{-1},MaskRefinement.offset(new byte[]{-1},1,1,-256));
        assertThrows(IllegalArgumentException.class,
                () -> MaskRefinement.offset(new byte[1],1,1,Integer.MIN_VALUE));
        assertThrows(IllegalArgumentException.class,
                () -> MaskRefinement.offset(new byte[1],4097,1,0));
    }
}
