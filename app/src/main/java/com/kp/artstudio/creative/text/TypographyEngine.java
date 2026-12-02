package com.kp.artstudio.creative.text;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;

/**
 * Extended Unicode-safe typography renderer using Android StaticLayout (HarfBuzz/ICU shaping).
 * Preserves legacy text layer defaults when extended attributes are absent.
 */
public final class TypographyEngine {
    private TypographyEngine() {}

    /** Dispatch for additive schema-1 style fields; plain legacy text retains its existing path. */
    public static boolean hasExtendedStyle(JSONObject layer) {
        return layer.has("letterSpacing") || layer.has("textStrokeWidth") || layer.has("textBgColor")
                || (layer.has("textGradientStart") && layer.has("textGradientEnd"))
                || layer.has("shadowRadius") || layer.has("shadowDx") || layer.has("shadowDy")
                || layer.has("shadowColor") || layer.has("textMaxLines");
    }

    public static Typeface resolveTypeface(JSONObject layer, File projectDir) {
        int style = layer.optInt("fontStyle", Typeface.NORMAL);
        String customFont = layer.optString("fontAsset", "");
        if (!customFont.isEmpty() && projectDir != null) {
            File fontFile = new File(projectDir, customFont);
            try {
                FontValidator.validateFontFile(fontFile);
                Typeface loaded = Typeface.createFromFile(fontFile);
                if (loaded != null) {
                    return Typeface.create(loaded, style);
                }
            } catch (IOException | RuntimeException ignored) {
                // Fall back gracefully to system font
            }
        }
        return Typeface.create(layer.optString("fontFamily", "sans-serif"), style);
    }

    public static void draw(Canvas canvas, RectF bounds, JSONObject layer, int alpha, File projectDir) {
        String text = layer.optString("text");
        float width = Math.max(1f, bounds.width());
        float height = Math.max(1f, bounds.height());

        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(layer.optInt("color", Color.WHITE));
        paint.setAlpha(Math.round(Color.alpha(layer.optInt("color", Color.WHITE)) * (alpha / 255f)));
        paint.setTextSize(Math.max(1f, (float) layer.optDouble("fontSize", 32.0)));
        paint.setTypeface(resolveTypeface(layer, projectDir));
        paint.setUnderlineText(layer.optBoolean("underline"));
        paint.setStrikeThruText(layer.optBoolean("strike"));

        float letterSpacing = (float) layer.optDouble("letterSpacing", 0.0);
        if (Math.abs(letterSpacing) > 1e-4f) {
            paint.setLetterSpacing(Math.max(-0.2f, Math.min(0.6f, letterSpacing)));
        }

        Layout.Alignment alignment;
        switch (layer.optString("alignment", "center")) {
            case "start":
                alignment = Layout.Alignment.ALIGN_NORMAL;
                break;
            case "end":
                alignment = Layout.Alignment.ALIGN_OPPOSITE;
                break;
            default:
                alignment = Layout.Alignment.ALIGN_CENTER;
                break;
        }

        int maxLines = Math.max(1, Math.min(50, layer.optInt("textMaxLines", 5)));
        float lineSpacing = (float) layer.optDouble("lineSpacing", 1.0);

        canvas.translate(bounds.left, bounds.top);
        canvas.clipRect(0, 0, width, height);

        if (layer.has("textBgColor") && layer.optInt("textBgColor", 0) != 0) {
            int bgColor = layer.optInt("textBgColor");
            float pad = Math.max(0f, (float) layer.optDouble("textBgPadding", 12.0));
            float radius = Math.max(0f, (float) layer.optDouble("textBgRadius", 16.0));
            Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bgPaint.setColor(bgColor);
            bgPaint.setAlpha(Math.round(Color.alpha(bgColor) * (alpha / 255f)));
            canvas.drawRoundRect(0, 0, width, height, radius, radius, bgPaint);
            if (pad > 0 && width > pad * 2 + 4) {
                canvas.translate(pad, 0);
                width -= pad * 2;
            }
        }

        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.max(1, Math.round(width)))
                .setAlignment(alignment)
                .setLineSpacing(0f, lineSpacing)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();

        float strokeWidth = (float) layer.optDouble("textStrokeWidth", 0.0);
        if (strokeWidth > 0.1f) {
            TextPaint strokePaint = new TextPaint(paint);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(Math.min(32f, strokeWidth));
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            strokePaint.setColor(layer.optInt("textStrokeColor", Color.BLACK));
            strokePaint.setAlpha(Math.round(Color.alpha(layer.optInt("textStrokeColor", Color.BLACK)) * (alpha / 255f)));
            strokePaint.clearShadowLayer();
            StaticLayout strokeLayout = StaticLayout.Builder.obtain(text, 0, text.length(), strokePaint, Math.max(1, Math.round(width)))
                    .setAlignment(alignment)
                    .setLineSpacing(0f, lineSpacing)
                    .setMaxLines(maxLines)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build();
            strokeLayout.draw(canvas);
        }

        float shadowRadius = (float) layer.optDouble("shadowRadius", 3.0);
        float shadowDx = (float) layer.optDouble("shadowDx", 1.0);
        float shadowDy = (float) layer.optDouble("shadowDy", 2.0);
        int shadowColor = layer.optInt("shadowColor", Color.BLACK);
        if (shadowRadius > 0f) {
            paint.setShadowLayer(Math.min(25f, shadowRadius), shadowDx, shadowDy, shadowColor);
        }

        if (layer.has("textGradientStart") && layer.has("textGradientEnd")) {
            int c0 = layer.optInt("textGradientStart");
            int c1 = layer.optInt("textGradientEnd");
            paint.setAlpha(alpha);
            paint.setShader(new LinearGradient(0, 0, width, Math.max(1f, layout.getHeight()), c0, c1, Shader.TileMode.CLAMP));
        }

        layout.draw(canvas);
    }
}
