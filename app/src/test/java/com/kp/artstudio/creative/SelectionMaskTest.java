package com.kp.artstudio.creative;
import com.kp.artstudio.creative.selection.SelectionMask;
import org.junit.Test;
import static org.junit.Assert.*;
public class SelectionMaskTest {
 @Test public void rectangleAndEllipse(){byte[] r=SelectionMask.geometry(5,5,1,1,4,4,false);
 assertEquals(255,r[12]&255);assertEquals(0,r[0]&255);assertEquals(255,r[6]&255);
 byte[] e=SelectionMask.geometry(5,5,0,0,5,5,true);assertEquals(255,e[12]&255);assertTrue((e[0]&255)<255);}
 @Test public void colorAndTransparent(){int[] s={0xffff0000,0xfffe0000,0xff00ff00,0x00ff0000};
 assertArrayEquals(new byte[]{-1,-1,0,0},SelectionMask.color(s,4,1,0xff0000,1));}
 @Test public void operationsAndSourceAlpha(){byte[] a={(byte)255,(byte)128,0},b={0,(byte)128,(byte)255};
 assertArrayEquals(new byte[]{-1,(byte)128,-1},SelectionMask.combine(a,b,3,1,false));
 assertArrayEquals(new byte[]{-1,64,0},SelectionMask.combine(a,b,3,1,true));
 assertArrayEquals(new byte[]{0,127,-1},SelectionMask.invert(a,3,1));
 int[] s={0x80112233,0x80445566,0xff778899};
 assertArrayEquals(new int[]{0x80112233,0x40445566,0x00778899},SelectionMask.apply(s,a,3,1));
 assertEquals(0x80445566,s[1]);}
 @Test public void featherAndBounds(){byte[] a={0,0,-1,0,0};byte[] f=SelectionMask.feather(a,5,1,1);
 assertArrayEquals(new byte[]{0,85,85,85,0},f);assertArrayEquals(new byte[]{0,0,-1,0,0},a);
 assertArrayEquals(new byte[]{-1},SelectionMask.feather(new byte[]{-1},1,1,256));
 assertThrows(IllegalArgumentException.class,()->SelectionMask.invert(a,Integer.MAX_VALUE,2));}
}
