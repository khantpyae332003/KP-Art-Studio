package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.drawing.DrawingEngine;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DrawingEngineTest {

    private static List<DrawingEngine.Point> line(float x0, float y0, float x1, float y1, int n) {
        List<DrawingEngine.Point> pts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            float t = n == 1 ? 0f : i / (float) (n - 1);
            pts.add(new DrawingEngine.Point(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, 1f));
        }
        return pts;
    }

    private static int[] blank(int w, int h) {
        return new int[w * h];   // fully transparent
    }

    private static int opaqueCount(int[] px) {
        int n = 0;
        for (int p : px) if (((p >>> 24) & 0xff) > 0) n++;
        return n;
    }

    @Test public void strokePaintsPixelsAlongThePath() {
        int w = 64, h = 64;
        int[] px = blank(w, h);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 6f;
        b.color = 0xffff0000;
        DrawingEngine.stroke(px, w, h, line(8, 32, 56, 32, 20), b, false);
        assertTrue("stroke should paint pixels", opaqueCount(px) > 100);
        // A pixel on the path should be red.
        int c = px[32 * w + 32];
        assertEquals(0xff, (c >>> 24) & 0xff);
        assertTrue("should be red", ((c >>> 16) & 0xff) > 200);
    }

    @Test public void strokeIsDeterministic() {
        int w = 48, h = 48;
        int[] a = blank(w, h), b2 = blank(w, h);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 8f;
        b.type = DrawingEngine.BrushType.SPRAY;
        b.color = 0xff00ff00;
        DrawingEngine.stroke(a, w, h, line(4, 4, 44, 44, 12), b, false);
        DrawingEngine.stroke(b2, w, h, line(4, 4, 44, 44, 12), b, false);
        assertArrayEquals(a, b2);
    }

    @Test public void eraserRemovesAlpha() {
        int w = 32, h = 32;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff3366cc);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 10f;
        b.type = DrawingEngine.BrushType.ERASER;
        DrawingEngine.stroke(px, w, h, line(16, 4, 16, 28, 10), b, true);
        int centre = px[16 * w + 16];
        assertTrue("centre alpha should drop, got " + ((centre >>> 24) & 0xff),
                ((centre >>> 24) & 0xff) < 200);
        assertEquals("outside stroke must remain opaque", 0xff,
                (px[2 * w + 2] >>> 24) & 0xff);
    }

    @Test public void ordinaryBrushDoesNotEraseExistingPixels() {
        int w = 32, h = 32;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff3366cc);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 10f;
        b.type = DrawingEngine.BrushType.ROUND;
        b.color = 0xffff0000;
        DrawingEngine.stroke(px, w, h, line(16, 4, 16, 28, 10), b, false);
        assertTrue("ordinary brush must not lower alpha",
                ((px[16 * w + 16] >>> 24) & 0xff) >= 0xff);
        assertEquals("outside stroke remains original", 0xff3366cc, px[2 * w + 2]);
    }

    @Test public void pressureModulatesStrokeWidth() {
        int w = 64, h = 64;
        int[] light = blank(w, h), heavy = blank(w, h);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 20f;
        b.color = 0xff000000;

        List<DrawingEngine.Point> lowP = new ArrayList<>();
        List<DrawingEngine.Point> highP = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            lowP.add(new DrawingEngine.Point(10 + i * 4, 32, 0.1f));
            highP.add(new DrawingEngine.Point(10 + i * 4, 32, 1.0f));
        }
        DrawingEngine.stroke(light, w, h, lowP, b, false);
        DrawingEngine.stroke(heavy, w, h, highP, b, false);
        assertTrue("heavier pressure should cover more pixels: "
                        + opaqueCount(light) + " vs " + opaqueCount(heavy),
                opaqueCount(heavy) > opaqueCount(light));
    }

    @Test public void smoothingProducesMorePointsAndStaysInBounds() {
        List<DrawingEngine.Point> pts = line(0, 0, 100, 100, 4);
        List<DrawingEngine.Point> sm = DrawingEngine.smooth(pts, 2);
        assertTrue("smoothing should densify", sm.size() > pts.size());
        for (DrawingEngine.Point p : sm) {
            assertTrue(p.x >= -0.01f && p.x <= 100.01f);
            assertTrue(p.y >= -0.01f && p.y <= 100.01f);
        }
    }

    @Test public void resampleProducesEvenSpacing() {
        List<DrawingEngine.Point> pts = line(0, 0, 100, 0, 2);
        List<DrawingEngine.Point> rs = DrawingEngine.resample(pts, 10f);
        assertTrue(rs.size() >= 10);
        for (int i = 1; i < rs.size(); i++) {
            float d = Math.abs(rs.get(i).x - rs.get(i - 1).x);
            assertTrue("spacing should be ~10, got " + d, d <= 10.5f);
        }
    }

    @Test public void filledEllipseCoversCentreButNotCorner() {
        int w = 64, h = 64;
        int[] px = blank(w, h);
        DrawingEngine.shape(px, w, h, DrawingEngine.ShapeType.ELLIPSE,
                8, 8, 56, 56, 0xff00ff00, 2f, true, 0);
        assertTrue("centre should be filled", ((px[32 * w + 32] >>> 24) & 0xff) > 200);
        assertEquals("corner should be empty", 0, (px[0] >>> 24) & 0xff);
    }

    @Test public void outlinedRectLeavesInteriorEmpty() {
        int w = 64, h = 64;
        int[] px = blank(w, h);
        DrawingEngine.shape(px, w, h, DrawingEngine.ShapeType.RECT,
                10, 10, 54, 54, 0xffff0000, 3f, false, 0);
        assertEquals("interior should be empty", 0, (px[32 * w + 32] >>> 24) & 0xff);
        assertTrue("border should be painted", ((px[10 * w + 32] >>> 24) & 0xff) > 100);
    }

    @Test public void starAndPolygonRenderSomething() {
        int w = 64, h = 64;
        int[] star = blank(w, h);
        DrawingEngine.shape(star, w, h, DrawingEngine.ShapeType.STAR,
                4, 4, 60, 60, 0xffffff00, 2f, true, 5);
        assertTrue("star should fill pixels", opaqueCount(star) > 50);

        int[] poly = blank(w, h);
        DrawingEngine.shape(poly, w, h, DrawingEngine.ShapeType.POLYGON,
                4, 4, 60, 60, 0xff00ffff, 2f, true, 6);
        assertTrue("hexagon should fill pixels", opaqueCount(poly) > 50);
    }

    @Test public void symmetryMirrorsTheStroke() {
        int w = 64, h = 64;
        int[] px = blank(w, h);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 4f;
        b.color = 0xff000000;
        // Stroke only on the left half.
        DrawingEngine.symmetricStroke(px, w, h, line(10, 32, 20, 32, 6), b, false, 1, 0);
        int left = (px[32 * w + 15] >>> 24) & 0xff;
        int right = (px[32 * w + (w - 15)] >>> 24) & 0xff;
        assertTrue("left should be painted", left > 0);
        assertTrue("mirror on the right should be painted", right > 0);
    }

    @Test public void radialSymmetryProducesMultipleCopies() {
        int w = 96, h = 96;
        int[] px = blank(w, h);
        DrawingEngine.Brush b = new DrawingEngine.Brush();
        b.size = 3f;
        b.color = 0xff000000;
        DrawingEngine.symmetricStroke(px, w, h, line(48, 10, 48, 20, 5), b, false, 4, 6);
        // Six sectors means the stroke appears in several places.
        assertTrue("radial symmetry should paint widely", opaqueCount(px) > 60);
    }

    @Test public void floodFillFillsEnclosedRegionOnly() {
        int w = 32, h = 32;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xffffffff);
        // Draw a closed black box border.
        DrawingEngine.shape(px, w, h, DrawingEngine.ShapeType.RECT,
                8, 8, 24, 24, 0xff000000, 2f, false, 0);
        int changed = DrawingEngine.floodFill(px, w, h, 16, 16, 0xffff0000, 10);
        assertTrue("should fill the interior", changed > 50);
        assertEquals("interior should be red", 0xffff0000, px[16 * w + 16]);
        assertEquals("outside should stay white", 0xffffffff, px[0]);
    }

    @Test public void floodFillOnSameColourIsANoOp() {
        int w = 8, h = 8;
        int[] px = new int[w * h];
        Arrays.fill(px, 0xff123456);
        assertEquals(0, DrawingEngine.floodFill(px, w, h, 4, 4, 0xff123456, 0));
    }

    @Test public void outOfBoundsAndNullInputsAreSafe() {
        DrawingEngine.stroke(null, 10, 10, line(0, 0, 5, 5, 3), new DrawingEngine.Brush(), false);
        DrawingEngine.stroke(new int[4], 10, 10, line(0, 0, 5, 5, 3), new DrawingEngine.Brush(), false);
        DrawingEngine.shape(null, 10, 10, DrawingEngine.ShapeType.RECT, 0, 0, 5, 5, 0, 1, true, 0);
        assertEquals(0, DrawingEngine.floodFill(null, 10, 10, 0, 0, 0, 0));
        assertEquals(0, DrawingEngine.floodFill(new int[100], 10, 10, -1, 0, 0, 0));
        assertEquals(0, DrawingEngine.floodFill(new int[100], 10, 10, 99, 99, 0, 0));
        assertTrue(DrawingEngine.smooth(null, 2).isEmpty());
        assertTrue(DrawingEngine.resample(null, 5f).isEmpty());
    }
}
