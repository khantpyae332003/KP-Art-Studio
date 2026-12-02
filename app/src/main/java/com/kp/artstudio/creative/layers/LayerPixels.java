package com.kp.artstudio.creative.layers;

import com.kp.artstudio.creative.color.ColorMath;
import org.json.JSONObject;

/** Raster primitives for isolated, same-size layers; straight (unpremultiplied) ARGB. */
public final class LayerPixels {
    private LayerPixels() {}
    private static int check(int[] a,int[] b,int w,int h) {
        long n=(long)w*h;
        if(w<=0||h<=0||n>16_777_216L||a==null||a.length!=n||(b!=null&&b.length!=n))
            throw new IllegalArgumentException("Invalid raster");
        return (int)n;
    }
    private static int mul(int a,int b){return (a*b+127)/255;}
    private static int channel(int p,int shift){return (p>>>shift)&255;}
    /** Clip top alpha to base alpha; never alter either input. */
    public static int[] clip(int[] top,int[] base,int w,int h){
        int n=check(top,base,w,h);if(base==null)throw new IllegalArgumentException("Missing base");
        int[] out=new int[n];for(int i=0;i<n;i++)out[i]=(top[i]&0xffffff)|(mul(top[i]>>>24,base[i]>>>24)<<24);return out;
    }
    /** Merge normal-blend isolated layers, with top opacity. Caller must render special blend modes first. */
    public static int[] mergeNormal(int[] bottom,int[] top,int w,int h,int opacity){
        int n=check(bottom,top,w,h);if(top==null||opacity<0||opacity>255)throw new IllegalArgumentException("Invalid top");
        int[] out=new int[n];
        for(int i=0;i<n;i++){
            int s=top[i],d=bottom[i],sa=mul(s>>>24,opacity),da=d>>>24;
            int den=sa*255+da*(255-sa);if(den==0){out[i]=0;continue;}
            int a=(den+127)/255, rgb=0;
            for(int shift=0;shift<=16;shift+=8){
                int num=channel(s,shift)*sa*255+channel(d,shift)*da*(255-sa);
                rgb|=((num+den/2)/den)<<shift;}
            out[i]=(a<<24)|rgb;
        }return out;
    }
    /** Apply existing color pipeline to an isolated composite, with optional selection coverage. */
    public static int[] adjust(int[] source,int w,int h,JSONObject settings,byte[] coverage,int opacity){
        int n=check(source,null,w,h);
        if((coverage!=null&&coverage.length!=n)||opacity<0||opacity>255)throw new IllegalArgumentException("Invalid coverage/opacity");
        int[] out=source.clone();if(opacity==0)return out;
        ColorMath.applyExtendedPipeline(out,w,h,settings,false);
        for(int i=0;i<n;i++){
            int orig=source[i];if((orig>>>24)==0){out[i]=orig;continue;}
            int a=coverage==null?opacity:mul(opacity,coverage[i]&255),rgb=0;
            for(int shift=0;shift<=16;shift+=8)
                rgb|=((channel(orig,shift)*(255-a)+channel(out[i],shift)*a+127)/255)<<shift;
            out[i]=(orig&0xff000000)|rgb;
        }return out;
    }
}
