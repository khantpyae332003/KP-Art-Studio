package com.kp.artstudio.creative.color;

/** Alpha-aware RGB spatial operations. The original alpha at each pixel is retained. */
final class SpatialColor {
    private SpatialColor() {}
    static void blur(int[] scratch,int[] dst,int w,int h,int radius){
        pass(scratch,dst,w,h,radius,true);
        pass(dst,scratch,w,h,radius,false);
        System.arraycopy(scratch,0,dst,0,w*h);
    }
    private static void pass(int[] src,int[] dst,int w,int h,int radius,boolean horizontal){
        int lines=horizontal?h:w,len=horizontal?w:h,step=horizontal?1:w;
        for(int l=0;l<lines;l++){
            int start=horizontal?l*w:l;
            long a=0,r=0,g=0,b=0;
            for(int k=-radius;k<=radius;k++){
                int p=src[start+clamp(k,len)*step],v=p>>>24;
                a+=v;r+=(long)((p>>>16)&255)*v;g+=(long)((p>>>8)&255)*v;b+=(long)(p&255)*v;
            }
            for(int i=0;i<len;i++){
                int idx=start+i*step,p=src[idx];
                dst[idx]=(p>>>24)==0||a==0?p:(p&0xff000000)|((int)((r+a/2)/a)<<16)|((int)((g+a/2)/a)<<8)|(int)((b+a/2)/a);
                int rem=src[start+clamp(i-radius,len)*step],add=src[start+clamp(i+radius+1,len)*step];
                int ar=rem>>>24,aa=add>>>24;
                a+=aa-ar;r+=(long)((add>>>16)&255)*aa-(long)((rem>>>16)&255)*ar;
                g+=(long)((add>>>8)&255)*aa-(long)((rem>>>8)&255)*ar;
                b+=(long)(add&255)*aa-(long)(rem&255)*ar;
            }
        }
    }
    private static int clamp(int p,int n){return Math.max(0,Math.min(n-1,p));}
    private static int clip(double v){return (int)Math.round(Math.max(0,Math.min(255,v)));}
    /** Edge-aware denoising followed by fine-detail enhancement/smoothing.
     * A fixed 3x3 neighborhood, RGB threshold excludes dissimilar edges;
     * original alpha and transparent RGB are retained.
     */
    static void restore(int[] pixels,int w,int h,double denoise,double texture){
        if(denoise==0&&texture==0)return;
        int[] src=pixels.clone();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int i=y*w+x,p=src[i],a=p>>>24;if(a==0)continue;
            int r=(p>>>16)&255,g=(p>>>8)&255,b=p&255;
            double sr=0,sg=0,sb=0,sum=0;
            for(int yy=Math.max(0,y-1);yy<=Math.min(h-1,y+1);yy++)
                for(int xx=Math.max(0,x-1);xx<=Math.min(w-1,x+1);xx++){
                    int q=src[yy*w+xx],qa=q>>>24;if(qa==0)continue;
                    int qr=(q>>>16)&255,qg=(q>>>8)&255,qb=q&255;
                    int delta=Math.max(Math.abs(qr-r),Math.max(Math.abs(qg-g),Math.abs(qb-b)));
                    double weight=qa*Math.max(0,1-delta/48.0);
                    sr+=qr*weight;sg+=qg*weight;sb+=qb*weight;sum+=weight;
                }
            if(sum==0)continue;
            double gain=texture*.7-denoise;
            pixels[i]=(p&0xff000000)|(clip(r+(r-sr/sum)*gain)<<16)|(clip(g+(g-sg/sum)*gain)<<8)|clip(b+(b-sb/sum)*gain);
        }
    }
}
