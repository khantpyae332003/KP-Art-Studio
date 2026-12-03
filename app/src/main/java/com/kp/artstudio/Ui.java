package com.kp.artstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.IntConsumer;

/** Small helpers that build the app's dark UI in code (no XML layouts, no libraries). */
final class Ui {
    static final int BG = 0xff0e0f15;
    static final int SURFACE = 0xff181a23;
    static final int SURFACE2 = 0xff242734;
    static final int STROKE = 0xff33364a;
    static final int ACCENT = 0xff8c7bff;
    static final int ACCENT2 = 0xff3fd9b8;
    static final int TEXT = 0xfff3f2fa;
    static final int MUTED = 0xff9496ad;
    static final int DANGER = 0xffff6b81;

    static final int[] PALETTE = {
            0xffffffff, 0xff000000, 0xff8a8a8a, 0xffff3b30, 0xffff7a1a, 0xffffcc00, 0xffb6f23a,
            0xff34c759, 0xff10b39a, 0xff32d2ff, 0xff0a84ff, 0xff5e5ce6, 0xffaf52de, 0xffff2d92,
            0xffff8fb1, 0xff8b5a2b, 0xfff2e3c6, 0xff1d2b53, 0xff2c6e49, 0xff7d1d3f
    };

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable outline(int fill, int stroke, int strokePx, float radiusPx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(strokePx, stroke);
        return g;
    }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView bold(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Rounded pill button. */
    static TextView pill(Context c, CharSequence s, boolean primary, View.OnClickListener l) {
        TextView b = text(c, s, 14, primary ? Color.WHITE : TEXT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        b.setMinHeight(dp(c, 40));
        b.setMinWidth(dp(c, 48));
        b.setBackground(round(primary ? ACCENT : SURFACE2, dp(c, 20)));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(l);
        return b;
    }

    /** Selectable chip. */
    static TextView chip(Context c, CharSequence s, boolean selected, View.OnClickListener l) {
        TextView b = text(c, s, 13, selected ? Color.WHITE : TEXT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        b.setMinHeight(dp(c, 34));
        b.setBackground(selected ? round(ACCENT, dp(c, 17)) : outline(SURFACE2, STROKE, 1, dp(c, 17)));
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }

    static void setChipSelected(Context c, TextView b, boolean selected) {
        b.setTextColor(selected ? Color.WHITE : TEXT);
        b.setBackground(selected ? round(ACCENT, dp(c, 17)) : outline(SURFACE2, STROKE, 1, dp(c, 17)));
    }

    static ImageView iconButton(Context c, int icon, String description, View.OnClickListener l) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(new Icons(icon, TEXT));
        int p = dp(c, 9);
        v.setPadding(p, p, p, p);
        v.setContentDescription(description);
        v.setBackground(round(SURFACE2, dp(c, 20)));
        v.setClickable(true);
        v.setFocusable(true);
        if (l != null) v.setOnClickListener(l);
        return v;
    }

    /** Bottom tool-bar tab: icon above label. */
    static LinearLayout toolTab(Context c, int icon, String label, View.OnClickListener l) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        t.setMinimumWidth(dp(c, 64));
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new Icons(icon, MUTED));
        t.addView(iv, new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24)));
        TextView tv = text(c, label, 11, MUTED);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(c, 3);
        t.addView(tv, lp);
        t.setClickable(true);
        t.setFocusable(true);
        t.setContentDescription(label);
        t.setOnClickListener(l);
        return t;
    }

    static void setTabActive(LinearLayout tab, boolean active) {
        int color = active ? ACCENT : MUTED;
        ImageView iv = (ImageView) tab.getChildAt(0);
        ((Icons) iv.getDrawable()).setColor(active ? ACCENT : MUTED);
        iv.invalidate();
        ((TextView) tab.getChildAt(1)).setTextColor(active ? TEXT : color);
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static void add(LinearLayout parent, View child, int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        int m = dp(parent.getContext(), marginDp);
        p.setMargins(m, m, m, m);
        parent.addView(child, p);
    }

    static HorizontalScrollView hscroll(Context c, View child) {
        HorizontalScrollView s = new HorizontalScrollView(c);
        s.setHorizontalScrollBarEnabled(false);
        s.setFillViewport(false);
        s.addView(child);
        return s;
    }

    static View spacer(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        return v;
    }

    interface SliderListener {
        void onChange(int value, boolean fromUser);
    }

    interface SliderEdges {
        void onStart();
        void onStop();
    }

    /** Labelled slider row ("Name   value" + SeekBar). */
    static LinearLayout slider(Context c, String name, int min, int max, int value, SliderListener l, SliderEdges edges) {
        LinearLayout col = column(c);
        col.setPadding(dp(c, 12), dp(c, 2), dp(c, 12), dp(c, 2));
        LinearLayout head = row(c);
        TextView n = text(c, name, 13, TEXT);
        TextView v = text(c, String.valueOf(value), 13, ACCENT);
        head.addView(n);
        head.addView(spacer(c));
        head.addView(v);
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));
        SeekBar s = new SeekBar(c);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(value);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean fromUser) {
                v.setText(String.valueOf(p));
                if (l != null) l.onChange(p, fromUser);
            }
            @Override public void onStartTrackingTouch(SeekBar b) { if (edges != null) edges.onStart(); }
            @Override public void onStopTrackingTouch(SeekBar b) { if (edges != null) edges.onStop(); }
        });
        col.addView(s, new LinearLayout.LayoutParams(-1, dp(c, 32)));
        col.setTag(s);
        return col;
    }

    static SeekBar seekOf(LinearLayout sliderRow) {
        return (SeekBar) sliderRow.getTag();
    }

    /** Horizontal row of colour swatches plus a custom-colour button. */
    static HorizontalScrollView palette(Activity a, int selected, IntConsumer onPick) {
        LinearLayout r = row(a);
        r.setPadding(dp(a, 8), dp(a, 4), dp(a, 8), dp(a, 4));
        int size = dp(a, 30);
        for (int col : PALETTE) {
            View sw = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(col);
            g.setStroke(dp(a, col == selected ? 3 : 1), col == selected ? ACCENT : 0x55ffffff);
            sw.setBackground(g);
            sw.setContentDescription(String.format("#%06X", col & 0xffffff));
            sw.setOnClickListener(v -> onPick.accept(col));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
            p.setMargins(dp(a, 4), 0, dp(a, 4), 0);
            r.addView(sw, p);
        }
        TextView custom = chip(a, "+", false, v -> colorDialog(a, selected, onPick));
        custom.setContentDescription(a.getString(R.string.custom_colour));
        Ui.add(r, custom, 4);
        return hscroll(a, r);
    }

    /** Simple HSV colour picker dialog. */
    static void colorDialog(Activity a, int initial, IntConsumer onPick) {
        float[] hsv = new float[3];
        Color.colorToHSV(initial, hsv);
        LinearLayout box = column(a);
        box.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), 0);
        View preview = new View(a);
        preview.setBackground(round(initial, dp(a, 10)));
        box.addView(preview, new LinearLayout.LayoutParams(-1, dp(a, 48)));
        Runnable update = () -> preview.setBackground(round(Color.HSVToColor(hsv), dp(a, 10)));
        box.addView(slider(a, a.getString(R.string.hue), 0, 360, Math.round(hsv[0]), (v, u) -> { hsv[0] = v; update.run(); }, null));
        box.addView(slider(a, a.getString(R.string.saturation), 0, 100, Math.round(hsv[1] * 100), (v, u) -> { hsv[1] = v / 100f; update.run(); }, null));
        box.addView(slider(a, a.getString(R.string.lightness), 0, 100, Math.round(hsv[2] * 100), (v, u) -> { hsv[2] = v / 100f; update.run(); }, null));
        dialog(a).setTitle(R.string.custom_colour).setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, w) -> onPick.accept(Color.HSVToColor(hsv))).show();
    }

    static AlertDialog.Builder dialog(Context c) {
        return new AlertDialog.Builder(c, android.R.style.Theme_Material_Dialog_Alert);
    }

    static void toast(Context c, int res) {
        Toast.makeText(c, res, Toast.LENGTH_SHORT).show();
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    /** Dark window + edge-to-edge safe padding (Android 15 enforces edge-to-edge). */
    @SuppressWarnings("deprecation")
    static void setupWindow(Activity a, View root) {
        a.getWindow().setStatusBarColor(BG);
        a.getWindow().setNavigationBarColor(BG);
        final int l = root.getPaddingLeft(), t = root.getPaddingTop(), r = root.getPaddingRight(), b = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int il, it, ir, ib;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                il = bars.left; it = bars.top; ir = bars.right; ib = bars.bottom;
            } else {
                il = insets.getSystemWindowInsetLeft(); it = insets.getSystemWindowInsetTop();
                ir = insets.getSystemWindowInsetRight(); ib = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(l + il, t + it, r + ir, b + ib);
            return insets;
        });
        root.requestApplyInsets();
    }

    /** Full-screen translucent busy overlay with a spinner. */
    static FrameLayout busyOverlay(Context c) {
        FrameLayout f = new FrameLayout(c);
        f.setBackgroundColor(0x99000000);
        f.setClickable(true);
        android.widget.ProgressBar pb = new android.widget.ProgressBar(c);
        f.addView(pb, new FrameLayout.LayoutParams(dp(c, 56), dp(c, 56), Gravity.CENTER));
        f.setVisibility(View.GONE);
        return f;
    }

    static ViewGroup.LayoutParams match() {
        return new ViewGroup.LayoutParams(-1, -1);
    }
}
