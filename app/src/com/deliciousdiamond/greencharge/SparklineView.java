package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Percentage-over-time chart used by the home card and history cards. */
public class SparklineView extends View {
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private int primaryColor;
    private int labelColor;
    private int gridColor;
    private int surfaceColor;
    private SessionStore.Session session;

    public SparklineView(Context context, AttributeSet attrs) {
        super(context, attrs);
        primaryColor = Ui.attrColor(context, R.attr.gcPrimary);
        labelColor = Ui.attrColor(context, R.attr.gcOnSurfaceVariant);
        gridColor = Ui.attrColor(context, R.attr.gcOutlineVariant);
        surfaceColor = Ui.attrColor(context, R.attr.gcSurface);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(1f, Ui.dp(context, 1f)));
        gridPaint.setColor(Ui.withAlpha(gridColor, 0x99));

        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelPaint.setTextSize(Ui.dp(context, 10f));
        labelPaint.setColor(labelColor);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(Ui.dp(context, 2.5f));
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setColor(primaryColor);

        fillPaint.setStyle(Paint.Style.FILL);
        haloPaint.setStyle(Paint.Style.FILL);
        haloPaint.setColor(surfaceColor);
        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(primaryColor);
    }

    public void setSession(SessionStore.Session session) {
        this.session = session;
        invalidate();
    }

    /** Updates chart colors in place during a palette transition. */
    public void setPalette(AppTheme.Palette palette) {
        if (palette == null) {
            return;
        }
        primaryColor = palette.primary;
        labelColor = palette.onSurfaceVariant;
        gridColor = palette.outlineVariant;
        surfaceColor = palette.surface;
        gridPaint.setColor(Ui.withAlpha(gridColor, 0x99));
        labelPaint.setColor(labelColor);
        linePaint.setColor(primaryColor);
        haloPaint.setColor(surfaceColor);
        dotPaint.setColor(primaryColor);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0f || height <= 0f) {
            return;
        }
        float left = Ui.dp(getContext(), 36f);
        float top = Ui.dp(getContext(), 8f);
        float right = width - Ui.dp(getContext(), 4f);
        float bottom = height - Ui.dp(getContext(), 20f);
        List<SessionStore.Sample> samples = session == null ? null : session.samples;

        if (samples == null || samples.size() < 2 || right <= left || bottom <= top
                || samples.get(samples.size() - 1).t <= samples.get(0).t) {
            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            labelPaint.setTextSize(Ui.dp(getContext(), 12f));
            canvas.drawText(getContext().getString(R.string.chart_insufficient),
                    width / 2f, height / 2f + Ui.dp(getContext(), 4f), labelPaint);
            return;
        }

        int minPercent = 100;
        int maxPercent = 0;
        for (SessionStore.Sample sample : samples) {
            minPercent = Math.min(minPercent, sample.pct);
            maxPercent = Math.max(maxPercent, sample.pct);
        }
        int yMin = Math.max(0, Math.floorDiv(minPercent - 5, 10) * 10);
        int yMax = Math.min(100, (int) Math.ceil((maxPercent + 5) / 10.0) * 10);
        if (yMax - yMin < 20) {
            if (yMin == 0) {
                yMax = Math.min(100, yMin + 20);
            } else if (yMax == 100) {
                yMin = Math.max(0, yMax - 20);
            }
        }
        if (yMax <= yMin) {
            yMax = Math.min(100, yMin + 10);
        }

        labelPaint.setTextAlign(Paint.Align.LEFT);
        labelPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        labelPaint.setTextSize(Ui.dp(getContext(), 10f));
        float labelHeight = Ui.dp(getContext(), 10f);

        // Horizontal guides and percentage labels.
        canvas.drawLine(left, top, right, top, gridPaint);
        canvas.drawLine(left, (top + bottom) / 2f, right, (top + bottom) / 2f, gridPaint);
        canvas.drawLine(left, bottom, right, bottom, gridPaint);
        labelPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(yMax + "%", left - Ui.dp(getContext(), 8f),
                top + labelHeight * 0.8f, labelPaint);
        canvas.drawText(yMin + "%", left - Ui.dp(getContext(), 8f),
                bottom, labelPaint);

        // Map samples into the plot rectangle.
        int count = samples.size();
        long tStart = samples.get(0).t;
        long tEnd = samples.get(count - 1).t;
        float plotWidth = right - left;
        float plotHeight = bottom - top;
        float[] xs = new float[count];
        float[] ys = new float[count];
        for (int i = 0; i < count; i++) {
            SessionStore.Sample sample = samples.get(i);
            xs[i] = left + (sample.t - tStart) / (float) (tEnd - tStart) * plotWidth;
            ys[i] = bottom - (sample.pct - yMin) / (float) (yMax - yMin) * plotHeight;
        }

        linePath.reset();
        linePath.moveTo(xs[0], ys[0]);
        for (int i = 1; i < count - 1; i++) {
            float midX = (xs[i] + xs[i + 1]) / 2f;
            float midY = (ys[i] + ys[i + 1]) / 2f;
            linePath.quadTo(xs[i], ys[i], midX, midY);
        }
        linePath.lineTo(xs[count - 1], ys[count - 1]);

        fillPath.set(linePath);
        fillPath.lineTo(xs[count - 1], bottom);
        fillPath.lineTo(xs[0], bottom);
        fillPath.close();
        fillPaint.setShader(new LinearGradient(0f, top, 0f, bottom,
                Ui.withAlpha(primaryColor, 0x55), Ui.withAlpha(primaryColor, 0x05),
                Shader.TileMode.CLAMP));
        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(linePath, linePaint);

        // End-point marker.
        canvas.drawCircle(xs[count - 1], ys[count - 1], Ui.dp(getContext(), 5.5f), haloPaint);
        canvas.drawCircle(xs[count - 1], ys[count - 1], Ui.dp(getContext(), 3.2f), dotPaint);

        // Time labels.
        labelPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(timeFormat.format(new Date(tStart)), left, height - Ui.dp(getContext(), 3f),
                labelPaint);
        long displayEnd = session.end > 0L ? session.end : tEnd;
        labelPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(timeFormat.format(new Date(displayEnd)), right,
                height - Ui.dp(getContext(), 3f), labelPaint);
    }
}
