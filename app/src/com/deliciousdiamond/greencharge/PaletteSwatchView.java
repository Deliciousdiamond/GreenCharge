package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** A miniature UI swatch that previews a complete three-role palette. */
public class PaletteSwatchView extends View {
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int highlightColor;
    private int defaultOutlineColor;
    private AppTheme.Palette palette;
    private boolean highlighted;

    public PaletteSwatchView(Context context, AttributeSet attrs) {
        super(context, attrs);
        highlightColor = Ui.attrColor(context, R.attr.gcPrimary);
        defaultOutlineColor = Ui.attrColor(context, R.attr.gcOutlineVariant);
        strokePaint.setStyle(Paint.Style.STROKE);
        cardPaint.setStyle(Paint.Style.FILL);
        haloPaint.setStyle(Paint.Style.FILL);
        accentPaint.setStyle(Paint.Style.FILL);
    }

    public void setPalette(AppTheme.Palette palette, boolean highlighted) {
        this.palette = palette;
        this.highlighted = highlighted;
        invalidate();
    }

    /** Includes the surrounding theme colors so selection rings also animate. */
    public void setPalette(AppTheme.Palette palette, boolean highlighted,
                           int highlightColor, int outlineColor) {
        this.palette = palette;
        this.highlighted = highlighted;
        this.highlightColor = highlightColor;
        this.defaultOutlineColor = outlineColor;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (palette == null) {
            return;
        }
        float width = getWidth();
        float height = getHeight();
        float inset = Ui.dp(getContext(), highlighted ? 3f : 2f);
        rect.set(inset, inset, width - inset, height - inset);
        float radius = Ui.dp(getContext(), 16f);

        fillPaint.setColor(palette.background);
        canvas.drawRoundRect(rect, radius, radius, fillPaint);
        strokePaint.setStrokeWidth(Ui.dp(getContext(), highlighted ? 2.2f : 1f));
        strokePaint.setColor(highlighted ? highlightColor : defaultOutlineColor);
        canvas.drawRoundRect(rect, radius, radius, strokePaint);

        // A white card holding the container color.
        rect.set(width * 0.18f, height * 0.44f, width * 0.82f, height * 0.82f);
        cardPaint.setColor(palette.surface);
        canvas.drawRoundRect(rect, Ui.dp(getContext(), 6f), Ui.dp(getContext(), 6f), cardPaint);

        float barTop = height * 0.62f;
        float barBottom = height * 0.73f;
        rect.set(width * 0.30f, barTop, width * 0.70f, barBottom);
        accentPaint.setColor(palette.primaryContainer);
        canvas.drawRoundRect(rect, (barBottom - barTop) / 2f, (barBottom - barTop) / 2f, accentPaint);

        // The primary accent "bubble" overlapping the top edge of the card.
        float cx = width * 0.5f;
        float cy = height * 0.37f;
        haloPaint.setColor(palette.surface);
        canvas.drawCircle(cx, cy, width * 0.25f, haloPaint);
        accentPaint.setColor(palette.primary);
        canvas.drawCircle(cx, cy, width * 0.19f, accentPaint);
    }
}
