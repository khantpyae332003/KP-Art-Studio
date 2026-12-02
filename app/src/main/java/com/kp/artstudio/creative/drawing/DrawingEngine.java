package com.kp.artstudio.creative.drawing;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java drawing engine: brush stamping, stroke smoothing, pressure
 * response, shape rasterisation, symmetry and flood fill.
 *
 * <p>Strokes are rasterised into an ARGB buffer so the same code drives the
 * on-screen preview and the exported bitmap. No Android dependency.
 */
public final class DrawingEngine {
    private DrawingEngine() {}

    // ---- Brush model --------------------------------------------------------

    public enum BrushType { ROUND, SOFT, PENCIL, MARKER, AIRBRUSH, CALLIGRAPHY, SPRAY, ERASER }

    /** A brush configuration. All sizes are in pixels at 1x. */
    public static final class Brush {
        public BrushType type = BrushType.ROUND;
        public float size = 12f;
        public float opacity = 1f;
        public float hardness = 0.8f;      // 0 = fully soft, 1 = hard edge
        public float spacing = 0.15f;      // fraction of size between stamps
        public float flow = 1f;            // per-stamp alpha multiplier
        public float jitter = 0f;          // positional scatter, fraction of size
        public float angle = 0f;           // for CALLIGRAPHY
        public float roundness = 1f;       // 1 = circle, <1 = ellipse
        public int color = 0xff000000;

        public Brush copy() {
            Brush b = new Brush();
            b.type = type; b.size = size; b.opacity = opacity; b.hardness = hardness;
            b.spacing = spacing; b.flow = flow; b.jitter = jitter; b.angle = angle;
            b.roundness = roundness; b.color = color;
            return b;
        }
    }

    /** A single input sample from the stylus or finger. */
    public static final class Point {
        public final float x, y, pressure;

        public Point(float x, float y, float pressure) {
            this.x = x;
            this.y = y;
            this.pressure = clamp01(pressure);
        }
    }

    // ---- Stroke smoothing ---------------------------------------------------

    /**
     * Chaikin-style corner cutting. Returns a denser, smoother polyline.
     * Iterations are capped so a long stroke cannot blow up memory.
     */
    public static List<Point> smooth(List<Point> input, int iterations) {
        if (input == null || input.size() < 3) return input == null ? new ArrayList<>() : input;
        List<Point> cur = new ArrayList<>(input);
        int iters = Math.max(0, Math.min(4, iterations));
        for (int it = 0; it < iters; it++) {
            if (cur.size() > 4000) break;
            List<Point> next = new ArrayList<>(cur.size() * 2);
            next.add(cur.get(0));
            for (int i = 0; i < cur.size() - 1; i++) {
                Point a = cur.get(i), b = cur.get(i + 1);
                next.add(new Point(a.x * 0.75f + b.x * 0.25f, a.y * 0.75f + b.y * 0.25f,
                        a.pressure * 0.75f + b.pressure * 0.25f));
                next.add(new Point(a.x * 0.25f + b.x * 0.75f, a.y * 0.25f + b.y * 0.75f,
                        a.pressure * 0.25f + b.pressure * 0.75f));
            }
            next.add(cur.get(cur.size() - 1));
            cur = next;
        }
        return cur;
    }

    /** Resamples a polyline at a fixed arc-length interval. */
    public static List<Point> resample(List<Point> input, float step) {
        List<Point> out = new ArrayList<>();
        if (input == null || input.isEmpty()) return out;
        if (step <= 0.01f) step = 0.01f;
        out.add(input.get(0));
        float carry = 0f;
        for (int i = 0; i < input.size() - 1; i++) {
            Point a = input.get(i), b = input.get(i + 1);
            float dx = b.x - a.x, dy = b.y - a.y;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 1e-4f) continue;
            float t = carry;
            while (t + step <= len) {
                t += step;
                float f = t / len;
                out.add(new Point(a.x + dx * f, a.y + dy * f,
                        a.pressure + (b.pressure - a.pressure) * f));
            }
            carry = t - len;
        }
        return out;
    }

    // ---- Stroke rendering ---------------------------------------------------

    /**
     * Renders a stroke into {@code px}. Pressure modulates width and opacity.
     *
     * @param px     ARGB buffer, length >= w*h
     * @param erase  when true the stroke subtracts alpha instead of adding colour
     */
    public static void stroke(int[] px, int w, int h, List<Point> points, Brush brush, boolean erase) {
        if (px == null || brush == null || points == null || points.isEmpty()) return;
        if (w <= 0 || h <= 0 || px.length < w * h) return;

        List<Point> path = resample(smooth(points, 2), Math.max(0.5f, brush.size * brush.spacing));
        if (path.isEmpty()) return;

        java.util.Random rnd = new java.util.Random(0xB0BACAFEL);
        for (Point p : path) {
            float pressure = 0.25f + 0.75f * p.pressure;
            float radius = Math.max(0.5f, brush.size * 0.5f * pressure);
            float jx = 0f, jy = 0f;
            if (brush.jitter > 0f) {
                jx = (rnd.nextFloat() - 0.5f) * 2f * brush.jitter * brush.size;
                jy = (rnd.nextFloat() - 0.5f) * 2f * brush.jitter * brush.size;
            }
            float alpha = brush.opacity * brush.flow * (0.35f + 0.65f * p.pressure);
            stamp(px, w, h, p.x + jx, p.y + jy, radius, brush, alpha, erase, rnd);
        }
    }

    /** Stamps one brush dab. */
    private static void stamp(int[] px, int w, int h, float cx, float cy, float radius,
                              Brush brush, float alpha, boolean erase, java.util.Random rnd) {
        int x0 = Math.max(0, (int) Math.floor(cx - radius - 1));
        int x1 = Math.min(w - 1, (int) Math.ceil(cx + radius + 1));
        int y0 = Math.max(0, (int) Math.floor(cy - radius - 1));
        int y1 = Math.min(h - 1, (int) Math.ceil(cy + radius + 1));
        if (x0 > x1 || y0 > y1) return;

        int cr = (brush.color >>> 16) & 0xff;
        int cg = (brush.color >>> 8) & 0xff;
        int cb = brush.color & 0xff;
        float hard = clamp01(brush.hardness);
        float round = clamp01(brush.roundness);
        double ang = Math.toRadians(brush.angle);
        double cosA = Math.cos(ang), sinA = Math.sin(ang);

        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float dx = x + 0.5f - cx;
                float dy = y + 0.5f - cy;
                // Rotate into brush space for calligraphy / ellipse.
                float rx = (float) (dx * cosA + dy * sinA);
                float ry = (float) (-dx * sinA + dy * cosA);
                if (round < 0.999f) rx /= Math.max(0.05f, round);
                float dist = (float) Math.sqrt(rx * rx + ry * ry);
                if (dist > radius) continue;

                float a;
                switch (brush.type) {
                    case PENCIL:
                        a = alpha * (0.55f + 0.45f * (1f - dist / radius));
                        break;
                    case AIRBRUSH:
                        a = alpha * 0.18f * (1f - dist / radius);
                        break;
                    case SPRAY:
                        a = rnd.nextFloat() < 0.25f ? alpha * 0.5f : 0f;
                        break;
                    case MARKER:
                        a = alpha * 0.75f;
                        break;
                    case SOFT:
                        a = alpha * softFalloff(dist / radius, hard * 0.5f);
                        break;
                    case CALLIGRAPHY:
                        a = alpha * softFalloff(dist / radius, 0.9f);
                        break;
                    case ERASER:
                        a = alpha;
                        break;
                    case ROUND:
                    default:
                        a = alpha * softFalloff(dist / radius, hard);
                        break;
                }
                if (a <= 0.001f) continue;
                int i = y * w + x;
                px[i] = blend(px[i], cr, cg, cb, a, erase);
            }
        }
    }

    /** 1 inside the hard core, smooth ramp to 0 at the rim. */
    private static float softFalloff(float t, float hardness) {
        if (t >= 1f) return 0f;
        float core = clamp01(hardness);
        if (t <= core) return 1f;
        float u = (t - core) / Math.max(1e-4f, 1f - core);
        return 1f - u * u * (3f - 2f * u);
    }

    private static int blend(int dst, int r, int g, int b, float a, boolean erase) {
        int da = (dst >>> 24) & 0xff;
        int dr = (dst >>> 16) & 0xff, dg = (dst >>> 8) & 0xff, db = dst & 0xff;
        if (erase) {
            int na = Math.round(da * (1f - clamp01(a)));
            return (na << 24) | (dr << 16) | (dg << 8) | db;
        }
        float sa = clamp01(a);
        float outA = sa + da / 255f * (1f - sa);
        if (outA <= 1e-4f) return 0;
        float nr = (r * sa + dr * (da / 255f) * (1f - sa)) / outA;
        float ng = (g * sa + dg * (da / 255f) * (1f - sa)) / outA;
        float nb = (b * sa + db * (da / 255f) * (1f - sa)) / outA;
        return (Math.round(outA * 255f) << 24)
                | (clamp8(nr) << 16) | (clamp8(ng) << 8) | clamp8(nb);
    }

    // ---- Shapes -------------------------------------------------------------

    public enum ShapeType { LINE, RECT, ROUND_RECT, ELLIPSE, POLYGON, STAR, ARROW }

    /** Rasterises a shape outline (or filled) into the buffer. */
    public static void shape(int[] px, int w, int h, ShapeType type,
                             float x0, float y0, float x1, float y1,
                             int color, float strokeWidth, boolean filled, int sides) {
        if (px == null || w <= 0 || h <= 0) return;
        float left = Math.min(x0, x1), right = Math.max(x0, x1);
        float top = Math.min(y0, y1), bottom = Math.max(y0, y1);
        float cx = (left + right) / 2f, cy = (top + bottom) / 2f;
        float rx = (right - left) / 2f, ry = (bottom - top) / 2f;
        float half = Math.max(0.5f, strokeWidth / 2f);

        int bx0 = Math.max(0, (int) Math.floor(left - half - 1));
        int bx1 = Math.min(w - 1, (int) Math.ceil(right + half + 1));
        int by0 = Math.max(0, (int) Math.floor(top - half - 1));
        int by1 = Math.min(h - 1, (int) Math.ceil(bottom + half + 1));

        int cr = (color >>> 16) & 0xff, cg = (color >>> 8) & 0xff, cb = color & 0xff;

        for (int y = by0; y <= by1; y++) {
            for (int x = bx0; x <= bx1; x++) {
                float fx = x + 0.5f, fy = y + 0.5f;
                boolean inside;
                float edgeDist;
                switch (type) {
                    case LINE: {
                        float d = distToSegment(fx, fy, x0, y0, x1, y1);
                        inside = d <= half;
                        edgeDist = d;
                        break;
                    }
                    case RECT: {
                        float dx = Math.max(left - fx, fx - right);
                        float dy = Math.max(top - fy, fy - bottom);
                        float d = Math.max(dx, dy);
                        inside = filled ? d <= 0 : Math.abs(d) <= half;
                        edgeDist = Math.abs(d);
                        break;
                    }
                    case ROUND_RECT: {
                        float rad = Math.min(rx, ry) * 0.25f;
                        float d = roundRectSdf(fx, fy, left, top, right, bottom, rad);
                        inside = filled ? d <= 0 : Math.abs(d) <= half;
                        edgeDist = Math.abs(d);
                        break;
                    }
                    case ELLIPSE: {
                        if (rx < 0.5f || ry < 0.5f) { inside = false; edgeDist = 1e9f; break; }
                        float nx = (fx - cx) / rx, ny = (fy - cy) / ry;
                        float d = (float) Math.sqrt(nx * nx + ny * ny);
                        float approx = (d - 1f) * Math.min(rx, ry);
                        inside = filled ? d <= 1f : Math.abs(approx) <= half;
                        edgeDist = Math.abs(approx);
                        break;
                    }
                    case POLYGON:
                    case STAR: {
                        int n = Math.max(3, sides);
                        float[] vx = new float[n * 2];
                        float[] vy = new float[n * 2];
                        int count = 0;
                        if (type == ShapeType.POLYGON) {
                            for (int k = 0; k < n; k++) {
                                double a = -Math.PI / 2 + 2 * Math.PI * k / n;
                                vx[count] = cx + rx * (float) Math.cos(a);
                                vy[count] = cy + ry * (float) Math.sin(a);
                                count++;
                            }
                        } else {
                            for (int k = 0; k < n * 2; k++) {
                                double a = -Math.PI / 2 + Math.PI * k / n;
                                float f = (k % 2 == 0) ? 1f : 0.45f;
                                vx[count] = cx + rx * f * (float) Math.cos(a);
                                vy[count] = cy + ry * f * (float) Math.sin(a);
                                count++;
                            }
                        }
                        boolean in = pointInPolygon(fx, fy, vx, vy, count);
                        float d = distToPolygon(fx, fy, vx, vy, count);
                        inside = filled ? in : d <= half;
                        edgeDist = d;
                        break;
                    }
                    case ARROW: {
                        float d = distToSegment(fx, fy, x0, y0, x1, y1);
                        // Arrow head: two short segments at the tip.
                        double ang = Math.atan2(y1 - y0, x1 - x0);
                        float hl = Math.max(8f, strokeWidth * 3f);
                        float ax = x1 - hl * (float) Math.cos(ang - 0.5);
                        float ay = y1 - hl * (float) Math.sin(ang - 0.5);
                        float bx = x1 - hl * (float) Math.cos(ang + 0.5);
                        float by = y1 - hl * (float) Math.sin(ang + 0.5);
                        float d2 = Math.min(distToSegment(fx, fy, x1, y1, ax, ay),
                                distToSegment(fx, fy, x1, y1, bx, by));
                        d = Math.min(d, d2);
                        inside = d <= half;
                        edgeDist = d;
                        break;
                    }
                    default:
                        inside = false;
                        edgeDist = 1e9f;
                }
                if (!inside) continue;
                // Anti-alias the rim.
                float a = 1f;
                if (!filled) {
                    a = clamp01(half + 0.5f - edgeDist);
                } else if (type == ShapeType.ELLIPSE || type == ShapeType.POLYGON
                        || type == ShapeType.STAR || type == ShapeType.ROUND_RECT) {
                    // edgeDist is the distance to the boundary, so interior
                    // pixels (edgeDist > 0.5) must be fully opaque.
                    a = clamp01(edgeDist + 0.5f);
                }
                if (a <= 0.001f) continue;
                int i = y * w + x;
                px[i] = blend(px[i], cr, cg, cb, a, false);
            }
        }
    }

    // ---- Symmetry -----------------------------------------------------------

    /**
     * Renders a stroke plus its mirror images about the canvas centre.
     * {@code mode}: 0 = none, 1 = vertical axis, 2 = horizontal, 3 = both,
     * 4 = radial with {@code radialCount} sectors.
     */
    public static void symmetricStroke(int[] px, int w, int h, List<Point> points,
                                       Brush brush, boolean erase, int mode, int radialCount) {
        if (points == null || points.isEmpty()) return;
        stroke(px, w, h, points, brush, erase);
        if (mode <= 0) return;

        if (mode == 1 || mode == 3) {
            stroke(px, w, h, mirrorX(points, w), brush, erase);
        }
        if (mode == 2 || mode == 3) {
            stroke(px, w, h, mirrorY(points, h), brush, erase);
        }
        if (mode == 3) {
            stroke(px, w, h, mirrorXY(points, w, h), brush, erase);
        }
        if (mode == 4) {
            int n = Math.max(2, Math.min(24, radialCount));
            float cx = w / 2f, cy = h / 2f;
            for (int k = 1; k < n; k++) {
                double a = 2 * Math.PI * k / n;
                stroke(px, w, h, rotate(points, cx, cy, a), brush, erase);
            }
        }
    }

    public static List<Point> mirrorX(List<Point> pts, int w) {
        List<Point> out = new ArrayList<>(pts.size());
        for (Point p : pts) out.add(new Point(w - p.x, p.y, p.pressure));
        return out;
    }

    public static List<Point> mirrorY(List<Point> pts, int h) {
        List<Point> out = new ArrayList<>(pts.size());
        for (Point p : pts) out.add(new Point(p.x, h - p.y, p.pressure));
        return out;
    }

    public static List<Point> mirrorXY(List<Point> pts, int w, int h) {
        List<Point> out = new ArrayList<>(pts.size());
        for (Point p : pts) out.add(new Point(w - p.x, h - p.y, p.pressure));
        return out;
    }

    public static List<Point> rotate(List<Point> pts, float cx, float cy, double angle) {
        List<Point> out = new ArrayList<>(pts.size());
        double c = Math.cos(angle), s = Math.sin(angle);
        for (Point p : pts) {
            float dx = p.x - cx, dy = p.y - cy;
            out.add(new Point((float) (cx + dx * c - dy * s),
                    (float) (cy + dx * s + dy * c), p.pressure));
        }
        return out;
    }

    // ---- Flood fill ---------------------------------------------------------

    /**
     * Scanline flood fill with tolerance. Returns the number of pixels changed.
     * Bounded by the buffer size, so it always terminates.
     */
    public static int floodFill(int[] px, int w, int h, int startX, int startY,
                                int newColor, int tolerance) {
        if (px == null || w <= 0 || h <= 0) return 0;
        if (startX < 0 || startY < 0 || startX >= w || startY >= h) return 0;
        int target = px[startY * w + startX];
        if (target == newColor) return 0;
        int tol = Math.max(0, Math.min(255, tolerance));
        boolean[] seen = new boolean[w * h];
        int changed = 0;
        int[] stack = new int[w * h];
        int sp = 0;
        stack[sp++] = startY * w + startX;

        while (sp > 0) {
            int idx = stack[--sp];
            if (seen[idx]) continue;
            int y = idx / w;
            int x = idx % w;
            // Walk left to the span start.
            int lx = x;
            while (lx > 0 && !seen[y * w + lx - 1] && matches(px[y * w + lx - 1], target, tol)) lx--;
            int rx = x;
            while (rx < w - 1 && !seen[y * w + rx + 1] && matches(px[y * w + rx + 1], target, tol)) rx++;

            for (int i = lx; i <= rx; i++) {
                int p = y * w + i;
                if (seen[p]) continue;
                seen[p] = true;
                px[p] = newColor;
                changed++;
                if (y > 0) {
                    int up = p - w;
                    if (!seen[up] && matches(px[up], target, tol)) stack[sp++] = up;
                }
                if (y < h - 1) {
                    int dn = p + w;
                    if (!seen[dn] && matches(px[dn], target, tol)) stack[sp++] = dn;
                }
            }
        }
        return changed;
    }

    private static boolean matches(int a, int b, int tol) {
        int aa = (a >>> 24) & 0xff, ba = (b >>> 24) & 0xff;
        if (Math.abs(aa - ba) > tol) return false;
        if (aa == 0 && ba == 0) return true;
        int ar = (a >>> 16) & 0xff, br = (b >>> 16) & 0xff;
        int ag = (a >>> 8) & 0xff, bg = (b >>> 8) & 0xff;
        int ab = a & 0xff, bb = b & 0xff;
        return Math.abs(ar - br) <= tol && Math.abs(ag - bg) <= tol && Math.abs(ab - bb) <= tol;
    }

    // ---- Geometry helpers ---------------------------------------------------

    static float distToSegment(float px, float py, float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float len2 = dx * dx + dy * dy;
        if (len2 < 1e-6f) return (float) Math.sqrt((px - x0) * (px - x0) + (py - y0) * (py - y0));
        float t = ((px - x0) * dx + (py - y0) * dy) / len2;
        t = Math.max(0f, Math.min(1f, t));
        float qx = x0 + t * dx, qy = y0 + t * dy;
        return (float) Math.sqrt((px - qx) * (px - qx) + (py - qy) * (py - qy));
    }

    private static float roundRectSdf(float px, float py, float l, float t, float r, float b, float rad) {
        float cx = (l + r) / 2f, cy = (t + b) / 2f;
        float hx = (r - l) / 2f - rad, hy = (b - t) / 2f - rad;
        float qx = Math.abs(px - cx) - hx;
        float qy = Math.abs(py - cy) - hy;
        float ox = Math.max(qx, 0f), oy = Math.max(qy, 0f);
        return (float) (Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0f) - rad);
    }

    private static boolean pointInPolygon(float px, float py, float[] vx, float[] vy, int n) {
        boolean in = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            if (((vy[i] > py) != (vy[j] > py))
                    && (px < (vx[j] - vx[i]) * (py - vy[i]) / (vy[j] - vy[i]) + vx[i])) {
                in = !in;
            }
        }
        return in;
    }

    private static float distToPolygon(float px, float py, float[] vx, float[] vy, int n) {
        float best = Float.MAX_VALUE;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            best = Math.min(best, distToSegment(px, py, vx[j], vy[j], vx[i], vy[i]));
        }
        return best;
    }

    private static float clamp01(float v) {
        if (!Float.isFinite(v)) return 0f;
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static int clamp8(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
