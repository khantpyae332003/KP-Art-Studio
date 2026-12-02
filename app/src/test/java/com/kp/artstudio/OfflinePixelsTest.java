package com.kp.artstudio;
import org.junit.Test;
import static org.junit.Assert.*;
public class OfflinePixelsTest {
    @Test public void stretchPreservesAlphaAndClamps() {
        assertEquals(0x80ff0000,OfflinePixels.stretch(0x80c82020,32,200));
        assertEquals(0x00112233,OfflinePixels.stretch(0x00112233,32,200));
    }
    @Test public void medianRemovesImpulseAndPreservesAlpha() {
        int n=0xff303030;
        assertEquals(n,OfflinePixels.denoise(0xffffffff,n,n,n,n,new int[5]));
        assertEquals(n,OfflinePixels.denoise(n,0,n,n,n,new int[5]));
    }
    @Test public void percentileCountsSamples() {
        long[] histogram=new long[256];histogram[20]=3;histogram[80]=5;
        assertEquals(20,OfflinePixels.percentile(histogram,3));
        assertEquals(80,OfflinePixels.percentile(histogram,4));
    }
}
