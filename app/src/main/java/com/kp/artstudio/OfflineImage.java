package com.kp.artstudio;

import android.graphics.Bitmap;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/** Bounded row-buffer processing. Caller owns both source and returned bitmap. */
final class OfflineImage {
    static final int NONE=0, ENHANCE=1, DENOISE=2, UPSCALE=3;
    static final int MAX_EDGE=2048;
    static Bitmap process(Bitmap source,int mode,int maxEdge,BooleanSupplier cancel) throws IOException {
        if(mode==NONE)return source;
        if(mode<ENHANCE||mode>UPSCALE||maxEdge<1||maxEdge>MAX_EDGE)
            throw new IOException("Unsupported offline image settings");
        int w=source.getWidth(),h=source.getHeight();
        if(w>MAX_EDGE||h>MAX_EDGE)throw new IOException("Image exceeds offline processing limit");
        if(cancel.getAsBoolean())throw new IOException("Canceled");
        if(mode==UPSCALE) {
            float s=Math.min(2f,maxEdge/(float)Math.max(w,h));
            return Bitmap.createScaledBitmap(source,Math.max(1,Math.round(w*s)),Math.max(1,Math.round(h*s)),true);
        }
        Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        boolean done=false;
        try {
            int[] row=new int[w], prev=new int[w], next=new int[w], result=new int[w], scratch=new int[5];
            int low=0, high=255;
            if(mode==ENHANCE) {
                long[] hist=new long[256]; long count=0;
                for(int y=0;y<h;y++) {
                    if(cancel.getAsBoolean())throw new IOException("Canceled");
                    source.getPixels(row,0,w,0,y,w,1);
                    for(int p:row)if((p>>>24)!=0){hist[OfflinePixels.luminance(p)]++;count++;}
                }
                if(count>0) {
                    low=OfflinePixels.percentile(hist,Math.max(1,count/100));
                    high=OfflinePixels.percentile(hist,count-count/100);
                    if(high-low<16){low=0;high=255;}
                }
            }
            for(int y=0;y<h;y++) {
                if(cancel.getAsBoolean())throw new IOException("Canceled");
                source.getPixels(row,0,w,0,y,w,1);
                if(mode==DENOISE) {
                    source.getPixels(prev,0,w,0,Math.max(0,y-1),w,1);
                    source.getPixels(next,0,w,0,Math.min(h-1,y+1),w,1);
                }
                for(int x=0;x<w;x++)result[x]=mode==ENHANCE
                        ?OfflinePixels.stretch(row[x],low,high)
                        :OfflinePixels.denoise(row[x],row[Math.max(0,x-1)],row[Math.min(w-1,x+1)],prev[x],next[x],scratch);
                out.setPixels(result,0,w,0,y,w,1);
            }
            done=true;
            return out;
        } finally {if(!done)out.recycle();}
    }
    private OfflineImage(){}
}
