package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Small drawing/theme helpers shared by activities and custom views. */
public final class Ui {
    private Ui() {
    }

    public static float dp(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    public static int attrColor(Context context, int attr) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(attr, value, true)) {
            if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                    && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                return value.data;
            }
            if (value.resourceId != 0) {
                return context.getColor(value.resourceId);
            }
        }
        return Color.BLACK;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static GradientDrawable rounded(Context context, float radiusDp, int fill) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    public static GradientDrawable roundedStroke(Context context, float radiusDp, int fill,
                                                 int strokeColor, float strokeDp) {
        GradientDrawable drawable = rounded(context, radiusDp, fill);
        drawable.setStroke(Math.max(1, Math.round(dp(context, strokeDp))), strokeColor);
        return drawable;
    }

    public static GradientDrawable oval(int fill) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fill);
        return drawable;
    }

    /** Rounded top corners, square bottom corners (used by the navigation bar). */
    public static GradientDrawable roundedTop(Context context, float radiusDp, int fill) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fill);
        float radius = dp(context, radiusDp);
        drawable.setCornerRadii(new float[]{radius, radius, radius, radius, 0f, 0f, 0f, 0f});
        return drawable;
    }

    /** Applies a rounded background with a theme-colored ripple and text color. */
    public static void styleButton(TextView view, int fill, int stroke, int textColor,
                                   float radiusDp, int rippleColor) {
        Context context = view.getContext();
        GradientDrawable content = stroke == Color.TRANSPARENT
                ? rounded(context, radiusDp, fill)
                : roundedStroke(context, radiusDp, fill, stroke, 1f);
        GradientDrawable mask = rounded(context, radiusDp, Color.WHITE);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask));
        view.setTextColor(textColor);
    }

    /** Icon-only button with a circular/rounded tonal background. */
    public static void styleIconButton(View view, float sizeDp, int background, int rippleColor) {
        Context context = view.getContext();
        GradientDrawable content = rounded(context, sizeDp / 2f, background);
        GradientDrawable mask = rounded(context, sizeDp / 2f, Color.WHITE);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask));
    }

    public static RippleDrawable transparentRipple(int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), null, null);
    }

    public static void setCard(View view, Context context, int fill, int stroke, float radiusDp) {
        view.setBackground(stroke == Color.TRANSPARENT
                ? rounded(context, radiusDp, fill)
                : roundedStroke(context, radiusDp, fill, stroke, 1f));
    }

    public static void setVisible(View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public static void tintSwitch(Switch sw, AppTheme.Palette p) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        sw.setTrackTintList(new ColorStateList(states, new int[]{
                p.primary, p.surfaceVariant
        }));
        sw.setThumbTintList(new ColorStateList(states, new int[]{
                p.onPrimary, p.outline
        }));
    }

    public static void tintSeekBar(SeekBar seekBar, AppTheme.Palette p) {
        seekBar.setProgressTintList(ColorStateList.valueOf(p.primary));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(p.primaryContainer));
        seekBar.setThumbTintList(ColorStateList.valueOf(p.primary));
    }
}
