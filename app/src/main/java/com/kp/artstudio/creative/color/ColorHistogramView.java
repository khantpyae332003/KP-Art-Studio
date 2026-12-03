package com.kp.artstudio.creative.color;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/**
 * Lightweight 256-bin RGB + Luminance histogram view.
 */
public final class ColorHistogramView extends View {
    private final int[][] histogram;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public ColorHistogramView(Context context) {
        this(context, null, null);
    }

    public ColorHistogramView(Context context, AttributeSet attrs) {
        this(context, attrs, null);
    }

    public ColorHistogramView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, null);
    }

    private ColorHistogramView(Context context, AttributeSet attrs, int[][] initial) {
        super(context, attrs);
        this.histogram = initial;
        setBackgroundColor(0xff0d131d);
    }

    public ColorHistogramView(Context context, int[][] histogram) {
        this(context, null, histogram);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = Math.round(160 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(Math.max(200, w), h);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (histogram == null || histogram.length < 4) return;
        int max = 1;
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i < 256; i++) {
                if (histogram[c][i] > max) max = histogram[c][i];
            }
        }
        float w = getWidth();
        float h = getHeight();
        int[] colors = {0x99ff5566, 0x9944dd88, 0x994499ff, 0xccffffff};
        for (int c = 0; c < 4; c++) {
            path.reset();
            path.moveTo(0, h);
            for (int i = 0; i < 256; i++) {
                float x = (i / 255f) * w;
                float y = h - (histogram[c][i] / (float) max) * (h - 8f);
                path.lineTo(x, y);
            }
            path.lineTo(w, h);
            path.close();
            paint.setStyle(c == 3 ? Paint.Style.STROKE : Paint.Style.FILL);
            paint.setStrokeWidth(c == 3 ? 2f : 1f);
            paint.setColor(colors[c]);
            canvas.drawPath(path, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.DKGRAY);
        paint.setStrokeWidth(1f);
        canvas.drawRect(0, 0, w - 1, h - 1, paint);
    }
}
