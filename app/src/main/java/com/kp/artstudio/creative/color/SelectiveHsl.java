package com.kp.artstudio.creative.color;

import org.json.JSONArray;
import org.json.JSONObject;

/** Six overlapping hue bands (red, yellow, green, cyan, blue, magenta).
 * Each band stores [hueDegrees, saturationDelta, lightnessDelta].
 * Original hue determines all band weights, preventing sequential hue drift.
 */
final class SelectiveHsl {
    private SelectiveHsl() {}
    static boolean active(JSONObject layer){return layer!=null && layer.optJSONArray("hslBands")!=null;}
    static void apply(int[] pixels,int count,JSONObject layer){
        if(!active(layer))return;
        JSONArray bands=layer.optJSONArray("hslBands");if(bands.length()!=6)return;
        double[][] values=new double[6][3];boolean any=false;
        for(int i=0;i<6;i++){
            JSONArray a=bands.optJSONArray(i);if(a==null||a.length()!=3)return;
            for(int k=0;k<3;k++){Object raw=a.opt(k);if(!(raw instanceof Number))return;
                double v=((Number)raw).doubleValue(),limit=k==0?180:1;
                if(!Double.isFinite(v)||Math.abs(v)>limit)return;values[i][k]=v;any|=v!=0;}
        }
        if(!any)return;
        for(int i=0;i<count;i++){
            int p=pixels[i];if((p>>>24)==0)continue;
            double r=((p>>>16)&255)/255.0,g=((p>>>8)&255)/255.0,b=(p&255)/255.0;
            double max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),d=max-min,l=(max+min)/2;
            if(d==0)continue; // hue is undefined for neutral pixels
            double s=d/(1-Math.abs(2*l-1));
            double h=60*(max==r?(g-b)/d:max==g?(b-r)/d+2:(r-g)/d+4);
            h=(h+360)%360;int lo=(int)(h/60),hi=(lo+1)%6;double f=h/60-lo;
            double dh=lerp(values[lo][0],values[hi][0],f),ds=lerp(values[lo][1],values[hi][1],f),dl=lerp(values[lo][2],values[hi][2],f);
            if(dh==0&&ds==0&&dl==0)continue;
            h=(h+dh+360)%360;s=unit(s+(ds>=0?(1-s)*ds:s*ds));l=unit(l+(dl>=0?(1-l)*dl:l*dl));
            double c=(1-Math.abs(2*l-1))*s,x=c*(1-Math.abs((h/60)%2-1)),m=l-c/2;
            double rr=0,gg=0,bb=0;
            switch((int)(h/60)){case 0:rr=c;gg=x;break;case 1:rr=x;gg=c;break;case 2:gg=c;bb=x;break;
                case 3:gg=x;bb=c;break;case 4:rr=x;bb=c;break;default:rr=c;bb=x;break;}
            pixels[i]=(p&0xff000000)|(channel(rr+m)<<16)|(channel(gg+m)<<8)|channel(bb+m);
        }
    }
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static double unit(double v){return Math.max(0,Math.min(1,v));}
    private static int channel(double v){return (int)Math.round(unit(v)*255);}
}
