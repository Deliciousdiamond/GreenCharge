package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.renderscript.Allocation;
import android.renderscript.Element;
import android.renderscript.RenderScript;
import android.renderscript.ScriptIntrinsicBlur;
import android.util.AttributeSet;
import android.view.View;

/**
 * Full-screen ambient background. Two soft light masks are blurred with a
 * Gaussian kernel (RenderScript, API 26+) and tinted with the live palette, so
 * colors can interpolate smoothly without re-blurring on every animation frame.
 * If RenderScript is unavailable, radial gradients provide a graceful fallback.
 */
public class BlurredAuraView extends View {
    private static final int MASK_WIDTH = 180;
    private static final int MASK_HEIGHT = 320;

    private static boolean sMasksPrepared;
    private static boolean sBlurAvailable;
    private static Bitmap sContainerMask;
    private static Bitmap sPrimaryMask;

    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fallbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dstRect = new RectF();
    private AppTheme.Palette palette;

    public BlurredAuraView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);
        setClickable(false);
        setWillNotDraw(false);
    }

    /** Updates tint colors; masks stay cached so this is safe to call every frame. */
    public void setPalette(AppTheme.Palette palette) {
        this.palette = palette;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (palette == null || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        ensureMasks(getContext().getApplicationContext());
        if (sBlurAvailable && sContainerMask != null && sPrimaryMask != null) {
            dstRect.set(0f, 0f, getWidth(), getHeight());
            bitmapPaint.setColorFilter(new PorterDuffColorFilter(
                    palette.primaryContainer, PorterDuff.Mode.SRC_IN));
            bitmapPaint.setAlpha(196);
            canvas.drawBitmap(sContainerMask, null, dstRect, bitmapPaint);
            bitmapPaint.setColorFilter(new PorterDuffColorFilter(
                    palette.primary, PorterDuff.Mode.SRC_IN));
            bitmapPaint.setAlpha(38);
            canvas.drawBitmap(sPrimaryMask, null, dstRect, bitmapPaint);
            bitmapPaint.setColorFilter(null);
        } else {
            drawGradientFallback(canvas);
        }
    }

    private static synchronized void ensureMasks(Context context) {
        if (sMasksPrepared) {
            return;
        }
        sMasksPrepared = true;
        try {
            sContainerMask = buildMask(context, true);
            sPrimaryMask = buildMask(context, false);
            sBlurAvailable = sContainerMask != null && sPrimaryMask != null;
        } catch (Throwable throwable) {
            // Some future/OEM ROMs may remove RenderScript. Keep the gradients.
            sBlurAvailable = false;
            sContainerMask = null;
            sPrimaryMask = null;
        }
    }

    @SuppressWarnings("deprecation")
    private static Bitmap buildMask(Context context, boolean container) {
        Bitmap raw = Bitmap.createBitmap(MASK_WIDTH, MASK_HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(raw);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFFFFFFFF);
        if (container) {
            drawBlob(canvas, paint, 0.88f, 0.07f, 0.42f, 0.22f, 188);
            drawBlob(canvas, paint, 0.08f, 0.17f, 0.34f, 0.19f, 160);
            drawBlob(canvas, paint, 0.02f, 0.94f, 0.38f, 0.18f, 156);
            drawBlob(canvas, paint, 0.98f, 0.91f, 0.36f, 0.20f, 150);
            drawBlob(canvas, paint, 0.52f, 0.55f, 0.42f, 0.18f, 36);
        } else {
            drawBlob(canvas, paint, 0.16f, 0.10f, 0.18f, 0.09f, 140);
            drawBlob(canvas, paint, 0.93f, 0.23f, 0.15f, 0.08f, 110);
            drawBlob(canvas, paint, 0.86f, 0.94f, 0.18f, 0.08f, 110);
        }

        RenderScript renderScript = null;
        Allocation input = null;
        Allocation output = null;
        try {
            renderScript = RenderScript.create(context);
            input = Allocation.createFromBitmap(renderScript, raw,
                    Allocation.MipmapControl.MIPMAP_NONE, Allocation.USAGE_SCRIPT);
            output = Allocation.createTyped(renderScript, input.getType());
            ScriptIntrinsicBlur blur = ScriptIntrinsicBlur.create(renderScript, Element.U8_4(renderScript));
            blur.setRadius(24f);
            blur.setInput(input);
            blur.forEach(output);
            Bitmap result = Bitmap.createBitmap(MASK_WIDTH, MASK_HEIGHT, Bitmap.Config.ARGB_8888);
            output.copyTo(result);
            raw.recycle();
            return result;
        } finally {
            if (input != null) {
                input.destroy();
            }
            if (output != null) {
                output.destroy();
            }
            if (renderScript != null) {
                renderScript.destroy();
            }
        }
    }

    private static void drawBlob(Canvas canvas, Paint paint, float cx, float cy,
                                float rx, float ry, int alpha) {
        paint.setAlpha(alpha);
        canvas.drawOval(
                (cx - rx) * MASK_WIDTH, (cy - ry) * MASK_HEIGHT,
                (cx + rx) * MASK_WIDTH, (cy + ry) * MASK_HEIGHT,
                paint);
    }

    private void drawGradientFallback(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        drawGradient(canvas, w * 0.88f, h * 0.07f, w * 0.62f,
                Ui.withAlpha(palette.primaryContainer, 150));
        drawGradient(canvas, w * 0.06f, h * 0.18f, w * 0.50f,
                Ui.withAlpha(palette.primaryContainer, 120));
        drawGradient(canvas, w * 0.05f, h * 0.94f, w * 0.58f,
                Ui.withAlpha(palette.primaryContainer, 120));
        drawGradient(canvas, w * 0.96f, h * 0.91f, w * 0.56f,
                Ui.withAlpha(palette.primaryContainer, 110));
        drawGradient(canvas, w * 0.16f, h * 0.10f, w * 0.26f,
                Ui.withAlpha(palette.primary, 24));
        drawGradient(canvas, w * 0.93f, h * 0.23f, w * 0.22f,
                Ui.withAlpha(palette.primary, 22));
    }

    private void drawGradient(Canvas canvas, float cx, float cy, float radius, int color) {
        fallbackPaint.setShader(new RadialGradient(cx, cy, radius, color,
                Ui.withAlpha(color, 0), Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), fallbackPaint);
    }
}
