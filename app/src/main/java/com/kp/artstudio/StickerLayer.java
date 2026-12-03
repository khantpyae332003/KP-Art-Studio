package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** A sticker: either an emoji drawn as text or a picture from the gallery. */
final class StickerLayer extends Layer {
    static final String[] EMOJI = {
            "😀", "😂", "🥰", "😍", "😎", "🤩", "😭", "😡", "🥳", "😴", "🤔", "😇",
            "❤️", "💜", "💛", "💔", "✨", "⭐", "🌟", "🔥", "💯", "💥", "💫", "🎉",
            "🌸", "🌺", "🌻", "🌹", "🍀", "🌈", "☀️", "🌙", "⛅", "❄️", "🌊", "🍃",
            "🐱", "🐶", "🐼", "🦋", "🐝", "🦄", "🍓", "🍩", "🍕", "☕", "🧋", "🍦",
            "👑", "💎", "🎀", "🎈", "🎁", "📷", "🎵", "🎧", "👍", "🙏", "👋", "💪",
            "😺", "👀", "💋", "🕶️", "🎂", "🏆", "✈️", "🚀", "🌍", "📍", "💬", "✅"
    };

    final String emoji;
    final Bitmap bitmap;
    private final float baseSize;
    private transient Paint paint;

    StickerLayer(String emoji, float size) {
        super("Sticker " + emoji);
        this.emoji = emoji;
        this.bitmap = null;
        this.baseSize = size;
    }

    StickerLayer(Bitmap bitmap) {
        super("Image");
        this.emoji = null;
        this.bitmap = bitmap;
        this.baseSize = 0;
    }

    private StickerLayer(StickerLayer o) {
        super(o);
        this.emoji = o.emoji;
        this.bitmap = o.bitmap; // bitmaps are never mutated, so sharing is safe
        this.baseSize = o.baseSize;
    }

    @Override Layer copy() { return new StickerLayer(this); }

    /** A duplicate with its own identity (for the Duplicate action). */
    StickerLayer duplicate() {
        StickerLayer s = emoji != null ? new StickerLayer(emoji, baseSize) : new StickerLayer(bitmap);
        s.cx = cx; s.cy = cy; s.scale = scale; s.rotation = rotation; s.opacity = opacity; s.flip = flip;
        return s;
    }

    private Paint paint() {
        if (paint == null) {
            paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            if (emoji != null) {
                paint.setTextSize(baseSize);
                paint.setTextAlign(Paint.Align.CENTER);
            }
        }
        return paint;
    }

    @Override float contentWidth() {
        if (bitmap != null) return bitmap.getWidth();
        return Math.max(baseSize * 0.6f, paint().measureText(emoji)) * 1.1f;
    }

    @Override float contentHeight() {
        if (bitmap != null) return bitmap.getHeight();
        Paint.FontMetrics fm = paint().getFontMetrics();
        return (fm.descent - fm.ascent) * 1.05f;
    }

    @Override
    void drawContent(Canvas c) {
        Paint p = paint();
        if (bitmap != null) {
            float w = bitmap.getWidth(), h = bitmap.getHeight();
            c.drawBitmap(bitmap, null, new RectF(-w / 2f, -h / 2f, w / 2f, h / 2f), p);
        } else {
            Paint.FontMetrics fm = p.getFontMetrics();
            float baseline = -(fm.ascent + fm.descent) / 2f;
            c.drawText(emoji, 0, baseline, p);
        }
    }
}
