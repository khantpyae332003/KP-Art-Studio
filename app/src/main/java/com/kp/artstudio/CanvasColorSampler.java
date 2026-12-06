package com.kp.artstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;
import java.util.function.Consumer;

/** Samples the real bounded composition, with touch and keyboard-accessible coordinate controls. */
final class CanvasColorSampler extends LinearLayout {
    private final TextView status;
    private final SampleView image;
    private final SeekBar xBar, yBar;
    private Bitmap bitmap;
    private Integer selected;
    private Consumer<Integer> listener = unused -> {};
    private int x = 500, y = 500;

    CanvasColorSampler(Context context) {
        super(context);
        setOrientation(VERTICAL);
        int pad = dp(12);
        setPadding(pad, pad, pad, pad);
        status = new TextView(context);
        status.setText(R.string.working);
        addView(status);
        image = new SampleView(context);
        image.setBackground(new ExportPreview.Checkerboard(dp(8)));
        image.setContentDescription(context.getText(R.string.ui_eyedropper));
        image.setFocusable(true);
        addView(image, new LayoutParams(-1, dp(180)));
        xBar = bar(R.string.ui_sample_x);
        yBar = bar(R.string.ui_sample_y);
        SeekBar.OnSeekBarChangeListener change = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                x = xBar.getProgress();
                y = yBar.getProgress();
                refresh();
            }
        };
        xBar.setOnSeekBarChangeListener(change);
        yBar.setOnSeekBarChangeListener(change);
    }

    private SeekBar bar(int label) {
        TextView caption = new TextView(getContext());
        caption.setText(label);
        addView(caption);
        SeekBar bar = new SeekBar(getContext());
        bar.setContentDescription(getContext().getText(label));
        bar.setMax(1000);
        bar.setProgress(500);
        bar.setEnabled(false);
        addView(bar, new LayoutParams(-1, dp(48)));
        return bar;
    }

    static Integer sample(Bitmap bitmap, int x, int y) {
        int px = Math.round(Math.max(0, Math.min(1000, x)) * (bitmap.getWidth() - 1) / 1000f);
        int py = Math.round(Math.max(0, Math.min(1000, y)) * (bitmap.getHeight() - 1) / 1000f);
        int color = bitmap.getPixel(px, py);
        return Color.alpha(color) == 0 ? null : color | 0xff000000;
    }

    void setBitmap(Bitmap value) {
        release();
        bitmap = value;
        xBar.setEnabled(true);
        yBar.setEnabled(true);
        refresh();
    }

    void setColorListener(Consumer<Integer> callback) { listener = callback; }
    Integer selectedColor() { return selected; }
    void failed() { status.setText(R.string.failed); }

    void release() {
        Bitmap old = bitmap;
        bitmap = null;
        selected = null;
        if (old != null) old.recycle();
        image.invalidate();
    }

    private void refresh() {
        if (bitmap == null) return;
        selected = sample(bitmap, x, y);
        status.setText(selected == null ? getContext().getText(R.string.ui_transparent_sample)
                : String.format(Locale.ROOT, "#%06X", selected & 0xffffff));
        image.invalidate();
        listener.accept(selected);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class SampleView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        SampleView(Context context) { super(context); }
        private RectF bounds() {
            if (bitmap == null) return new RectF();
            float scale = Math.min(getWidth() / (float) bitmap.getWidth(), getHeight() / (float) bitmap.getHeight());
            float w = scale * bitmap.getWidth(), h = scale * bitmap.getHeight();
            return new RectF((getWidth() - w) / 2, (getHeight() - h) / 2,
                    (getWidth() + w) / 2, (getHeight() + h) / 2);
        }
        @Override protected void onDraw(Canvas canvas) {
            if (bitmap == null) return;
            RectF b = bounds();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawBitmap(bitmap, null, b, paint);
            float cx = b.left + b.width() * x / 1000f, cy = b.top + b.height() * y / 1000f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(Color.BLACK);
            paint.setStrokeWidth(dp(4));
            canvas.drawCircle(cx, cy, dp(8), paint);
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(dp(2));
            canvas.drawCircle(cx, cy, dp(8), paint);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (bitmap == null) return false;
            RectF b = bounds();
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN && !b.contains(event.getX(), event.getY())) return false;
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
                xBar.setProgress(Math.round(1000 * (event.getX() - b.left) / Math.max(1, b.width())));
                yBar.setProgress(Math.round(1000 * (event.getY() - b.top) / Math.max(1, b.height())));
                if (action == MotionEvent.ACTION_UP) performClick();
                return true;
            }
            return action == MotionEvent.ACTION_CANCEL;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
