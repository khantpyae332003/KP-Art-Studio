package com.kp.artstudio.creative.selection;

/** Eight-bit coverage masks in source pixel coordinates. Inputs are never mutated. */
public final class SelectionMask {
    private SelectionMask() {}
    private static int size(int w, int h) {
        long n = (long) w * h;
        if (w <= 0 || h <= 0 || n > 16_777_216L) throw new IllegalArgumentException("Invalid mask size");
        return (int) n;
    }
    private static void check(byte[] m, int w, int h) {
        if (m == null || m.length != size(w,h)) throw new IllegalArgumentException("Invalid mask");
    }
    public static byte[] geometry(int w, int h, double left, double top, double right, double bottom, boolean ellipse) {
        byte[] out = new byte[size(w,h)];
        if (!Double.isFinite(left) || !Double.isFinite(top) || !Double.isFinite(right)
                || !Double.isFinite(bottom) || right <= left || bottom <= top)
            throw new IllegalArgumentException("Invalid bounds");
        double rx=(right-left)/2, ry=(bottom-top)/2, cx=left+rx, cy=top+ry;
        int x0=(int)Math.max(0,Math.min(w,Math.floor(left))), x1=(int)Math.max(0,Math.min(w,Math.ceil(right)));
        int y0=(int)Math.max(0,Math.min(h,Math.floor(top))), y1=(int)Math.max(0,Math.min(h,Math.ceil(bottom)));
        for(int y=y0;y<y1;y++) for(int x=x0;x<x1;x++) {
            int hits=0;
            for(int sy=0;sy<4;sy++) for(int sx=0;sx<4;sx++) {
                double px=x+(sx+.5)/4, py=y+(sy+.5)/4;
                boolean inside=ellipse ? Math.pow((px-cx)/rx,2)+Math.pow((py-cy)/ry,2)<=1
                        : px>=left && px<right && py>=top && py<bottom;
                if(inside) hits++;
            }
            out[y*w+x]=(byte)Math.round(hits*255/16f);
        }
        return out;
    }
    /** RGB distance selection, excluding fully transparent source pixels. */
    public static byte[] color(int[] source,int w,int h,int rgb,int tolerance) {
        int n=size(w,h);
        if(source==null || source.length!=n || tolerance<0 || tolerance>442) throw new IllegalArgumentException("Invalid color selection");
        byte[] out=new byte[n]; int limit=tolerance*tolerance;
        for(int i=0;i<n;i++){
            int p=source[i]; if((p>>>24)==0) continue;
            int r=((p>>>16)&255)-((rgb>>>16)&255),g=((p>>>8)&255)-((rgb>>>8)&255),b=(p&255)-(rgb&255);
            if(r*r+g*g+b*b<=limit) out[i]=(byte)255;
        }
        return out;
    }
    public static byte[] invert(byte[] mask,int w,int h){
        check(mask,w,h);byte[] out=new byte[mask.length];
        for(int i=0;i<out.length;i++)out[i]=(byte)(255-(mask[i]&255));return out;
    }
    /** Union via max; subtraction removes coverage proportionally. */
    public static byte[] combine(byte[] a,byte[] b,int w,int h,boolean subtract){
        check(a,w,h);check(b,w,h);byte[] out=new byte[a.length];
        for(int i=0;i<out.length;i++){int x=a[i]&255,y=b[i]&255;out[i]=(byte)(subtract?(x*(255-y)+127)/255:Math.max(x,y));}return out;
    }
    /** Two-pass sliding box feather; edge replication, O(pixel count), radius 0..256. */
    public static byte[] feather(byte[] mask,int w,int h,int radius){
        check(mask,w,h);if(radius<0||radius>256)throw new IllegalArgumentException("Invalid radius");
        if(radius==0)return mask.clone();
        byte[] tmp=new byte[mask.length],out=new byte[mask.length];int span=2*radius+1;
        for(int y=0;y<h;y++){int sum=0,row=y*w;for(int k=-radius;k<=radius;k++)sum+=mask[row+clamp(k,w)]&255;
            for(int x=0;x<w;x++){tmp[row+x]=(byte)((sum+span/2)/span);
                sum+=(mask[row+clamp(x+radius+1,w)]&255)-(mask[row+clamp(x-radius,w)]&255);}}
        for(int x=0;x<w;x++){int sum=0;for(int k=-radius;k<=radius;k++)sum+=tmp[clamp(k,h)*w+x]&255;
            for(int y=0;y<h;y++){out[y*w+x]=(byte)((sum+span/2)/span);
                sum+=(tmp[clamp(y+radius+1,h)*w+x]&255)-(tmp[clamp(y-radius,h)*w+x]&255);}}
        return out;
    }
    private static int clamp(int x,int n){return Math.max(0,Math.min(n-1,x));}
    /** Return a separate ARGB image with coverage multiplied into the original alpha. */
    public static int[] apply(int[] source,byte[] mask,int w,int h){
        check(mask,w,h);if(source==null||source.length!=mask.length)throw new IllegalArgumentException("Invalid pixels");
        int[] out=source.clone();for(int i=0;i<out.length;i++)out[i]=(source[i]&0x00ffffff)|(((source[i]>>>24)*(mask[i]&255)+127)/255<<24);return out;
    }
}
