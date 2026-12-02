package com.kp.artstudio;

/** Deterministic local image processing, not learned inference. */
final class OfflinePixels {
    static int stretch(int pixel, int lo, int hi) {
        if ((pixel >>> 24) == 0 || hi <= lo) return pixel;
        return (pixel & 0xff000000) | scale((pixel >>> 16)&255,lo,hi)<<16
                | scale((pixel >>> 8)&255,lo,hi)<<8 | scale(pixel&255,lo,hi);
    }
    private static int scale(int v,int lo,int hi) {
        return Math.max(0,Math.min(255,(v-lo)*255/(hi-lo)));
    }
    static int luminance(int p) {
        return (77*((p>>>16)&255)+150*((p>>>8)&255)+29*(p&255))>>>8;
    }
    static int percentile(long[] histogram,long rank) {
        if (rank <= 0) return 0;
        long total=0;
        for(int i=0;i<histogram.length;i++) {
            total+=histogram[i];
            if(total>=rank)return i;
        }
        return histogram.length-1;
    }
    /** Median of the center and four neighbors, with transparent neighbors excluded. */
    static int denoise(int c,int a,int b,int d,int e,int[] scratch) {
        if ((c>>>24)==0) return c;
        if ((a>>>24)!=(c>>>24))a=c;
        if ((b>>>24)!=(c>>>24))b=c;
        if ((d>>>24)!=(c>>>24))d=c;
        if ((e>>>24)!=(c>>>24))e=c;
        int result=c&0xff000000;
        for(int shift=0;shift<=16;shift+=8) {
            scratch[0]=(c>>>shift)&255; scratch[1]=(a>>>shift)&255;
            scratch[2]=(b>>>shift)&255; scratch[3]=(d>>>shift)&255; scratch[4]=(e>>>shift)&255;
            for(int i=1;i<5;i++) {
                int v=scratch[i], j=i-1;
                while(j>=0&&scratch[j]>v){scratch[j+1]=scratch[j];j--;}
                scratch[j+1]=v;
            }
            result|=scratch[2]<<shift;
        }
        return result;
    }
    private OfflinePixels(){}
}
