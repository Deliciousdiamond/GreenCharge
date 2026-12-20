package com.deliciousdiamond.greencharge;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/** Circular 270-degree battery gauge. Only animates while actually visible. */
public class BatteryGaugeView extends View {
    private static final int START_ANGLE = 135;
    private static final int SWEEP_ANGLE = 270;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint signPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private int primaryColor;
    private int onSurfaceColor;
    private int onSurfaceVariantColor;
    private AppTheme.Palette palette;

    private int targetPercent;
    private float shownPercent;
    private float spinDegrees;
    private boolean charging;
    private boolean low;
    private boolean labelActive;
    private boolean attached;
    private String label = "";
    private ValueAnimator percentAnimator;
    private ValueAnimator spinAnimator;

    public BatteryGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        primaryColor = Ui.attrColor(context, R.attr.gcPrimary);
        onSurfaceColor = Ui.attrColor(context, R.attr.gcOnSurface);
        onSurfaceVariantColor = Ui.attrColor(context, R.attr.gcOnSurfaceVariant);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeWidth(Ui.dp(context, 15f));
        trackPaint.setColor(Ui.withAlpha(primaryColor, 0x3D));

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setStrokeWidth(Ui.dp(context, 15f));
        progressPaint.setColor(primaryColor);

        spinPaint.setStyle(Paint.Style.STROKE);
        spinPaint.setStrokeCap(Paint.Cap.ROUND);
        spinPaint.setStrokeWidth(Ui.dp(context, 2.4f));
        spinPaint.setColor(Ui.withAlpha(primaryColor, 0x66));

        numberPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        numberPaint.setColor(onSurfaceColor);
        signPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        signPaint.setColor(onSurfaceColor);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelPaint.setTextAlign(Paint.Align.CENTER);

        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setData(int percent, boolean charging, boolean low, String label) {
        targetPercent = Math.max(0, Math.min(100, percent));
        this.charging = charging;
        this.low = low;
        this.labelActive = charging || low;
        this.label = label == null ? "" : label;
        labelPaint.setColor(labelActive ? primaryColor : onSurfaceVariantColor);
        setContentDescription(getContext().getString(R.string.cd_gauge, targetPercent, this.label));
        if (attached) {
            animateToTarget();
        } else {
            invalidate();
        }
        updateSpinAnimation();
    }

    /** Updates every color used by the gauge without recreating the view. */
    public void setPalette(AppTheme.Palette palette) {
        this.palette = palette;
        if (palette == null) {
            return;
        }
        primaryColor = palette.primary;
        onSurfaceColor = palette.onSurface;
        onSurfaceVariantColor = palette.onSurfaceVariant;
        trackPaint.setColor(Ui.withAlpha(primaryColor, 0x3D));
        progressPaint.setColor(primaryColor);
        spinPaint.setColor(Ui.withAlpha(primaryColor, 0x66));
        numberPaint.setColor(onSurfaceColor);
        signPaint.setColor(onSurfaceColor);
        labelPaint.setColor(labelActive ? primaryColor : onSurfaceVariantColor);
        invalidate();
    }

    private void animateToTarget() {
        if (percentAnimator != null) {
            percentAnimator.cancel();
        }
        if (!attached || Math.abs(shownPercent - targetPercent) < 0.01f) {
            shownPercent = targetPercent;
            invalidate();
            return;
        }
        percentAnimator = ValueAnimator.ofFloat(shownPercent, targetPercent);
        percentAnimator.setDuration(650L);
        percentAnimator.setInterpolator(new DecelerateInterpolator());
        percentAnimator.addUpdateListener(animation -> {
            shownPercent = (float) animation.getAnimatedValue();
            invalidate();
        });
        percentAnimator.start();
    }

    private void updateSpinAnimation() {
        boolean shouldSpin = attached && charging && getVisibility() == VISIBLE
                && getWindowVisibility() == VISIBLE && isShown();
        if (shouldSpin) {
            if (spinAnimator == null) {
                spinAnimator = ValueAnimator.ofFloat(0f, 360f);
                spinAnimator.setDuration(5200L);
                spinAnimator.setRepeatCount(ValueAnimator.INFINITE);
                spinAnimator.setInterpolator(new LinearInterpolator());
                spinAnimator.addUpdateListener(animation -> {
                    spinDegrees = (float) animation.getAnimatedValue();
                    invalidate();
                });
                spinAnimator.start();
            }
        } else if (spinAnimator != null) {
            spinAnimator.cancel();
            spinAnimator = null;
            spinDegrees = 0f;
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        animateToTarget();
        updateSpinAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        if (percentAnimator != null) {
            percentAnimator.cancel();
            percentAnimator = null;
        }
        if (spinAnimator != null) {
            spinAnimator.cancel();
            spinAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (spinPaint != null) {
            updateSpinAnimation();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (spinPaint != null) {
            updateSpinAnimation();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        float size = Math.min(width, height);
        if (size <= 0f) {
            return;
        }
        float cx = width / 2f;
        float cy = height / 2f;
        float stroke = Ui.dp(getContext(), 15f);
        float radius = size / 2f - stroke / 2f - Ui.dp(getContext(), 2f);

        arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
        canvas.drawArc(arcBounds, START_ANGLE, SWEEP_ANGLE, false, trackPaint);

        float progress = Math.max(0f, Math.min(100f, shownPercent)) / 100f;
        if (progress > 0.002f) {
            canvas.drawArc(arcBounds, START_ANGLE, SWEEP_ANGLE * progress, false, progressPaint);
        }

        if (charging) {
            float innerRadius = radius - Ui.dp(getContext(), 13f);
            if (innerRadius > 0f) {
                arcBounds.set(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius);
                canvas.drawArc(arcBounds, START_ANGLE + spinDegrees, 42f, false, spinPaint);
            }
        }

        String number = String.valueOf(Math.round(shownPercent));
        float numberSize = size * 0.30f;
        numberPaint.setTextSize(numberSize);
        signPaint.setTextSize(size * 0.115f);
        labelPaint.setTextSize(size * 0.058f);

        float numberWidth = numberPaint.measureText(number);
        float signWidth = signPaint.measureText("%");
        float gap = Ui.dp(getContext(), 2f);
        float startX = cx - (numberWidth + gap + signWidth) / 2f;
        float baseline = cy + size * 0.065f;
        canvas.drawText(number, startX, baseline, numberPaint);
        canvas.drawText("%", startX + numberWidth + gap, baseline - numberSize * 0.11f, signPaint);
        if (!label.isEmpty()) {
            canvas.drawText(label, cx, baseline + size * 0.19f, labelPaint);
        }
    }
}
