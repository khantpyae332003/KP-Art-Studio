package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

/** Movable, scalable, rotatable text. StaticLayout handles complex scripts such as Myanmar and Thai. */
final class TextLayer extends Layer {
    static final String[] FONT_NAMES = {"Sans", "Sans Bold", "Serif", "Serif Italic", "Mono", "Condensed",
            "Light", "Bold Italic", "Casual", "Cursive", "Black"};

    static Typeface font(int i) {
        switch (i) {
            case 1: return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
            case 2: return Typeface.SERIF;
            case 3: return Typeface.create(Typeface.SERIF, Typeface.ITALIC);
            case 4: return Typeface.MONOSPACE;
            case 5: return Typeface.create("sans-serif-condensed", Typeface.NORMAL);
            case 6: return Typeface.create("sans-serif-light", Typeface.NORMAL);
            case 7: return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC);
            case 8: return Typeface.create("casual", Typeface.NORMAL);
            case 9: return Typeface.create("cursive", Typeface.NORMAL);
            case 10: return Typeface.create("sans-serif-black", Typeface.NORMAL);
            default: return Typeface.SANS_SERIF;
        }
    }

    String text;
    int color = Color.WHITE;
    int font = 1;
    float textSize;
    float strokeWidth = 0f;          // fraction of text size, 0..0.25
    int strokeColor = Color.BLACK;
    float shadow = 0.35f;             // 0..1
    int shadowColor = 0xcc000000;
    boolean background = false;
    int backgroundColor = 0xcc000000;
    int align = 1;                    // 0 left, 1 centre, 2 right

    private transient StaticLayout layout;
    private transient TextPaint paint;
    private transient String builtKey;

    TextLayer(String text, float textSize) {
        super("Text");
        this.text = text;
        this.textSize = textSize;
    }

    private TextLayer(TextLayer o) {
        super(o);
        text = o.text; color = o.color; font = o.font; textSize = o.textSize; strokeWidth = o.strokeWidth;
        strokeColor = o.strokeColor; shadow = o.shadow; shadowColor = o.shadowColor; background = o.background;
        backgroundColor = o.backgroundColor; align = o.align;
    }

    @Override Layer copy() { return new TextLayer(this); }

    /** A duplicate with its own identity (for the Duplicate action). */
    TextLayer duplicate() {
        TextLayer t = new TextLayer(text, textSize);
        t.color = color; t.font = font; t.strokeWidth = strokeWidth; t.strokeColor = strokeColor; t.shadow = shadow;
        t.shadowColor = shadowColor; t.background = background; t.backgroundColor = backgroundColor; t.align = align;
        t.cx = cx; t.cy = cy; t.scale = scale; t.rotation = rotation; t.opacity = opacity; t.flip = flip;
        return t;
    }

    private float pad() { return textSize * 0.35f; }

    private void ensureLayout() {
        String key = text + "|" + font + "|" + textSize + "|" + align;
        if (layout != null && key.equals(builtKey)) return;
        paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(font(font));
        paint.setTextSize(textSize);
        String t = text.isEmpty() ? " " : text;
        int width = (int) Math.ceil(StaticLayout.getDesiredWidth(t, paint)) + 2;
        Layout.Alignment a = align == 0 ? Layout.Alignment.ALIGN_NORMAL : align == 2 ? Layout.Alignment.ALIGN_OPPOSITE : Layout.Alignment.ALIGN_CENTER;
        layout = StaticLayout.Builder.obtain(t, 0, t.length(), paint, Math.max(1, width))
                .setAlignment(a).setIncludePad(true).build();
        builtKey = key;
    }

    @Override float contentWidth() { ensureLayout(); return layout.getWidth() + pad() * 2; }
    @Override float contentHeight() { ensureLayout(); return layout.getHeight() + pad() * 2; }

    @Override
    void drawContent(Canvas c) {
        ensureLayout();
        float w = contentWidth(), h = contentHeight();
        if (background) {
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(backgroundColor);
            float r = textSize * 0.3f;
            c.drawRoundRect(new RectF(-w / 2f, -h / 2f, w / 2f, h / 2f), r, r, bg);
        }
        c.save();
        c.translate(-w / 2f + pad(), -h / 2f + pad());
        float sh = shadow * textSize * 0.12f;
        if (strokeWidth > 0f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(strokeWidth * textSize);
            paint.setColor(strokeColor);
            if (shadow > 0) paint.setShadowLayer(sh * 1.2f + 1, sh * 0.6f, sh, shadowColor); else paint.clearShadowLayer();
            layout.draw(c);
            paint.clearShadowLayer();
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        if (shadow > 0 && strokeWidth <= 0f) paint.setShadowLayer(sh * 1.2f + 1, sh * 0.6f, sh, shadowColor); else paint.clearShadowLayer();
        layout.draw(c);
        paint.clearShadowLayer();
        c.restore();
    }
}
