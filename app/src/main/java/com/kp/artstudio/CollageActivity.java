package com.kp.artstudio;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Collage maker: 2–6 photos in grid layouts with spacing, rounded cells and a background colour. */
public class CollageActivity extends Activity {
    static final String EXTRA_URIS = "com.kp.artstudio.URIS";
    private static final int OUTPUT_LONG_SIDE = 2048;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Bitmap> photos = new ArrayList<>();
    private List<float[][]> layouts = new ArrayList<>();
    private float[][] offsets;
    private int layoutIndex = 0;
    private float ratio = 1f;
    private int spacing = 25, radius = 0, background = Color.WHITE;
    private CollageView view;
    private FrameLayout busyView;
    private LinearLayout layoutRow;
    private boolean busy;

    private int dp(float v) { return Ui.dp(this, v); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);
        Ui.setupWindow(this, root);

        LinearLayout top = Ui.row(this);
        top.setPadding(dp(8), dp(6), dp(8), dp(6));
        Ui.add(top, Ui.iconButton(this, Icons.BACK, getString(R.string.back), v -> finish()), 2);
        TextView title = Ui.bold(this, getString(R.string.home_collage), 16, Ui.TEXT);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Ui.add(top, Ui.pill(this, getString(R.string.next), true, v -> exportToEditor()), 2);
        root.addView(top);

        FrameLayout stage = new FrameLayout(this);
        view = new CollageView(this);
        stage.addView(view, new FrameLayout.LayoutParams(-1, -1));
        busyView = Ui.busyOverlay(this);
        stage.addView(busyView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout panel = Ui.column(this);
        panel.setBackground(Ui.round(Ui.SURFACE, dp(18)));
        panel.setPadding(0, dp(6), 0, dp(6));
        layoutRow = Ui.row(this);
        layoutRow.setPadding(dp(8), 0, dp(8), 0);
        panel.addView(Ui.hscroll(this, layoutRow));
        final float[] ratios = {1f, 4f / 5f, 9f / 16f, 16f / 9f, 3f / 4f};
        String[] names = {"1:1", "4:5", "9:16", "16:9", "3:4"};
        LinearLayout ratioRow = Ui.row(this);
        ratioRow.setPadding(dp(8), 0, dp(8), 0);
        TextView[] chips = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            chips[i] = Ui.chip(this, names[i], i == 0, v -> {
                ratio = ratios[idx];
                for (int j = 0; j < chips.length; j++) Ui.setChipSelected(this, chips[j], j == idx);
                view.invalidate();
            });
            Ui.add(ratioRow, chips[i], 3);
        }
        Ui.add(ratioRow, Ui.chip(this, getString(R.string.shuffle), false, v -> { Collections.rotate(photos, 1); view.invalidate(); }), 3);
        panel.addView(Ui.hscroll(this, ratioRow));
        panel.addView(Ui.slider(this, getString(R.string.spacing), 0, 100, spacing, (v, u) -> { spacing = v; view.invalidate(); }, null));
        panel.addView(Ui.slider(this, getString(R.string.corner_radius), 0, 100, radius, (v, u) -> { radius = v; view.invalidate(); }, null));
        LinearLayout palHolder = Ui.column(this);
        Runnable[] build = new Runnable[1];
        build[0] = () -> {
            palHolder.removeAllViews();
            palHolder.addView(Ui.palette(this, background, col -> { background = col; view.invalidate(); build[0].run(); }));
        };
        build[0].run();
        panel.addView(palHolder);
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));

        ArrayList<Uri> uris = getIntent().getParcelableArrayListExtra(EXTRA_URIS);
        if (uris == null || uris.size() < HomeActivity.COLLAGE_MIN) {
            Ui.toast(this, getString(R.string.collage_pick_hint, HomeActivity.COLLAGE_MIN, HomeActivity.COLLAGE_MAX));
            finish();
            return;
        }
        setBusy(true);
        worker.execute(() -> {
            ArrayList<Bitmap> loaded = new ArrayList<>();
            for (Uri u : uris) {
                try { loaded.add(ImageIO.decode(this, u, 1280)); } catch (Throwable ignored) { }
            }
            main.post(() -> {
                setBusy(false);
                if (loaded.size() < HomeActivity.COLLAGE_MIN) {
                    Ui.toast(this, R.string.open_failed);
                    finish();
                    return;
                }
                photos.addAll(loaded);
                layouts = layoutsFor(photos.size());
                offsets = new float[photos.size()][2];
                buildLayoutRow();
                view.invalidate();
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }

    private void setBusy(boolean on) {
        busy = on;
        busyView.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void buildLayoutRow() {
        layoutRow.removeAllViews();
        for (int i = 0; i < layouts.size(); i++) {
            final int idx = i;
            LayoutThumb t = new LayoutThumb(this, layouts.get(i), i == layoutIndex);
            t.setContentDescription(getString(R.string.layout_n, i + 1));
            t.setOnClickListener(v -> {
                layoutIndex = idx;
                buildLayoutRow();
                view.invalidate();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(46), dp(46));
            p.setMargins(dp(4), dp(4), dp(4), dp(4));
            layoutRow.addView(t, p);
        }
    }

    // ------------------------------------------------------------------ layouts
    private static float[] r(float l, float t, float rr, float b) { return new float[]{l, t, rr, b}; }

    private static float[][] cols(int n) {
        float[][] c = new float[n][];
        for (int i = 0; i < n; i++) c[i] = r(i / (float) n, 0, (i + 1) / (float) n, 1);
        return c;
    }

    private static float[][] rows(int n) {
        float[][] c = new float[n][];
        for (int i = 0; i < n; i++) c[i] = r(0, i / (float) n, 1, (i + 1) / (float) n);
        return c;
    }

    private static float[][] grid(int cs, int rs) {
        float[][] c = new float[cs * rs][];
        for (int y = 0; y < rs; y++)
            for (int x = 0; x < cs; x++) c[y * cs + x] = r(x / (float) cs, y / (float) rs, (x + 1) / (float) cs, (y + 1) / (float) rs);
        return c;
    }

    /** Two rows: `top` cells over `bottom` cells, split at `split`. */
    private static float[][] twoRows(int top, int bottom, float split) {
        float[][] c = new float[top + bottom][];
        for (int i = 0; i < top; i++) c[i] = r(i / (float) top, 0, (i + 1) / (float) top, split);
        for (int i = 0; i < bottom; i++) c[top + i] = r(i / (float) bottom, split, (i + 1) / (float) bottom, 1);
        return c;
    }

    /** One big cell on the left, `n` stacked cells on the right. */
    private static float[][] bigLeft(int n, float split) {
        float[][] c = new float[n + 1][];
        c[0] = r(0, 0, split, 1);
        for (int i = 0; i < n; i++) c[i + 1] = r(split, i / (float) n, 1, (i + 1) / (float) n);
        return c;
    }

    static List<float[][]> layoutsFor(int n) {
        List<float[][]> l = new ArrayList<>();
        switch (n) {
            case 2:
                l.add(cols(2)); l.add(rows(2)); l.add(new float[][]{r(0, 0, .62f, 1), r(.62f, 0, 1, 1)});
                l.add(new float[][]{r(0, 0, 1, .62f), r(0, .62f, 1, 1)});
                break;
            case 3:
                l.add(bigLeft(2, .6f)); l.add(twoRows(1, 2, .55f)); l.add(cols(3)); l.add(rows(3)); l.add(twoRows(2, 1, .45f));
                break;
            case 4:
                l.add(grid(2, 2)); l.add(twoRows(1, 3, .62f)); l.add(bigLeft(3, .62f)); l.add(cols(4)); l.add(rows(4));
                break;
            case 5:
                l.add(twoRows(2, 3, .55f)); l.add(twoRows(3, 2, .45f));
                l.add(new float[][]{r(0, 0, .5f, 1), r(.5f, 0, .75f, .5f), r(.75f, 0, 1, .5f), r(.5f, .5f, .75f, 1), r(.75f, .5f, 1, 1)});
                l.add(bigLeft(4, .5f));
                break;
            default:
                l.add(grid(2, 3)); l.add(grid(3, 2));
                l.add(new float[][]{r(0, 0, .667f, .667f), r(.667f, 0, 1, .333f), r(.667f, .333f, 1, .667f), r(0, .667f, .333f, 1), r(.333f, .667f, .667f, 1), r(.667f, .667f, 1, 1)});
                l.add(twoRows(3, 3, .5f));
                break;
        }
        return l;
    }

    // ------------------------------------------------------------------ rendering
    private float outW() { return ratio >= 1 ? OUTPUT_LONG_SIDE : OUTPUT_LONG_SIDE * ratio; }
    private float outH() { return ratio >= 1 ? OUTPUT_LONG_SIDE / ratio : OUTPUT_LONG_SIDE; }

    private RectF cell(float[] c, float W, float H, float sp) {
        return new RectF(c[0] * (W - sp) + sp, c[1] * (H - sp) + sp, c[2] * (W - sp), c[3] * (H - sp));
    }

    /** Draws the collage into a W x H area at the canvas origin. Shared by the preview and the export. */
    private void render(Canvas c, float W, float H) {
        Paint bg = new Paint();
        bg.setColor(background);
        c.drawRect(0, 0, W, H, bg);
        if (photos.isEmpty() || layouts.isEmpty()) return;
        float[][] cells = layouts.get(layoutIndex);
        float sp = spacing / 100f * Math.min(W, H) * 0.06f;
        float rad = radius / 100f * Math.min(W, H) * 0.08f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < cells.length; i++) {
            Bitmap b = photos.get(i % photos.size());
            RectF r = cell(cells[i], W, H, sp);
            if (r.width() <= 1 || r.height() <= 1) continue;
            float s = Math.max(r.width() / b.getWidth(), r.height() / b.getHeight());
            float ox = (b.getWidth() * s - r.width()), oy = (b.getHeight() * s - r.height());
            float[] off = offsets[i % offsets.length];
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(r.left - ox * (0.5f + off[0] * 0.5f), r.top - oy * (0.5f + off[1] * 0.5f));
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            sh.setLocalMatrix(m);
            p.setShader(sh);
            c.drawRoundRect(r, rad, rad, p);
        }
    }

    private void exportToEditor() {
        if (busy || photos.isEmpty()) return;
        final int w = Math.round(outW()), h = Math.round(outH());
        final Bitmap out;
        try {
            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            Ui.toast(this, R.string.processing_failed);
            return;
        }
        render(new Canvas(out), w, h);
        setBusy(true);
        worker.execute(() -> {
            File f = null;
            try { f = ImageIO.saveTemp(this, out, "collage.png"); } catch (Exception ignored) { }
            final File file = f;
            main.post(() -> {
                setBusy(false);
                if (file == null) { Ui.toast(this, R.string.processing_failed); return; }
                Intent i = new Intent(this, EditorActivity.class);
                i.putExtra(EditorActivity.EXTRA_FILE, file.getAbsolutePath());
                startActivity(i);
            });
        });
    }

    // ------------------------------------------------------------------ views
    private final class CollageView extends View {
        private int activeCell = -1;
        private float lastX, lastY;
        private final RectF area = new RectF();

        CollageView(Context c) {
            super(c);
            setContentDescription(c.getString(R.string.collage_canvas));
        }

        private void computeArea() {
            float pad = dp(16);
            float W = outW(), H = outH();
            float s = Math.min((getWidth() - 2 * pad) / W, (getHeight() - 2 * pad) / H);
            area.set((getWidth() - W * s) / 2f, (getHeight() - H * s) / 2f, (getWidth() + W * s) / 2f, (getHeight() + H * s) / 2f);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(Ui.BG);
            if (getWidth() == 0) return;
            computeArea();
            c.save();
            c.translate(area.left, area.top);
            render(c, area.width(), area.height());
            c.restore();
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (photos.isEmpty() || layouts.isEmpty()) return true;
            float x = e.getX(), y = e.getY();
            float[][] cells = layouts.get(layoutIndex);
            float W = area.width(), H = area.height();
            float sp = spacing / 100f * Math.min(W, H) * 0.06f;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    activeCell = -1;
                    for (int i = 0; i < cells.length; i++) {
                        RectF r = cell(cells[i], W, H, sp);
                        r.offset(area.left, area.top);
                        if (r.contains(x, y)) activeCell = i;
                    }
                    lastX = x;
                    lastY = y;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (activeCell >= 0) {
                        Bitmap b = photos.get(activeCell % photos.size());
                        RectF r = cell(cells[activeCell], W, H, sp);
                        float s = Math.max(r.width() / b.getWidth(), r.height() / b.getHeight());
                        float ox = b.getWidth() * s - r.width(), oy = b.getHeight() * s - r.height();
                        float[] off = offsets[activeCell % offsets.length];
                        if (ox > 1) off[0] = Math.max(-1f, Math.min(1f, off[0] - 2f * (x - lastX) / ox));
                        if (oy > 1) off[1] = Math.max(-1f, Math.min(1f, off[1] - 2f * (y - lastY) / oy));
                        invalidate();
                    }
                    lastX = x;
                    lastY = y;
                    break;
                case MotionEvent.ACTION_UP:
                    performClick();
                    activeCell = -1;
                    break;
                default:
                    activeCell = -1;
                    break;
            }
            return true;
        }
    }

    /** Small preview of a layout's cells. */
    private static final class LayoutThumb extends View {
        private final float[][] cells;
        private final boolean selected;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        LayoutThumb(Context c, float[][] cells, boolean selected) {
            super(c);
            this.cells = cells;
            this.selected = selected;
            setClickable(true);
            setBackground(Ui.round(selected ? Ui.ACCENT : Ui.SURFACE2, Ui.dp(c, 8)));
        }

        @Override
        protected void onDraw(Canvas c) {
            float pad = getWidth() * 0.16f, gap = getWidth() * 0.04f;
            float W = getWidth() - 2 * pad, H = getHeight() - 2 * pad;
            paint.setColor(selected ? Color.WHITE : 0xffb9b6d8);
            for (float[] cell : cells) {
                c.drawRect(pad + cell[0] * W + gap / 2, pad + cell[1] * H + gap / 2, pad + cell[2] * W - gap / 2, pad + cell[3] * H - gap / 2, paint);
            }
        }
    }
}
