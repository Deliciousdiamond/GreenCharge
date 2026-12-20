package com.deliciousdiamond.greencharge;

import android.content.Context;

/**
 * The three requested palette states:
 * - gray-white while not charging and battery is fine,
 * - red-white while not charging and battery is at or below 20%,
 * - green-white while connected to a charger (including "full").
 */
public final class AppTheme {
    public enum Mode {
        IDLE, LOW, CHARGING
    }

    public static final int LOW_BATTERY_THRESHOLD = 20;

    private AppTheme() {
    }

    public static Mode modeFor(BatterySnapshot snapshot) {
        if (snapshot != null && snapshot.isPlugged()) {
            return Mode.CHARGING;
        }
        if (snapshot != null && snapshot.percent <= LOW_BATTERY_THRESHOLD) {
            return Mode.LOW;
        }
        return Mode.IDLE;
    }

    public static Mode detect(Context context) {
        return modeFor(BatterySnapshot.read(context));
    }

    public static int themeRes(Mode mode) {
        switch (mode) {
            case LOW:
                return R.style.Theme_GreenCharge_Low;
            case CHARGING:
                return R.style.Theme_GreenCharge_Charging;
            case IDLE:
            default:
                return R.style.Theme_GreenCharge_Gray;
        }
    }

    public static final class Palette {
        public final int background;
        public final int surface;
        public final int surfaceContainer;
        public final int surfaceContainerHigh;
        public final int surfaceVariant;
        public final int onSurface;
        public final int onSurfaceVariant;
        public final int primary;
        public final int onPrimary;
        public final int primaryContainer;
        public final int onPrimaryContainer;
        public final int secondaryContainer;
        public final int onSecondaryContainer;
        public final int outline;
        public final int outlineVariant;
        public final int ripple;

        private Palette(Context context, int[] ids) {
            background = context.getColor(ids[0]);
            surface = context.getColor(ids[1]);
            surfaceContainer = context.getColor(ids[2]);
            surfaceContainerHigh = context.getColor(ids[3]);
            surfaceVariant = context.getColor(ids[4]);
            onSurface = context.getColor(ids[5]);
            onSurfaceVariant = context.getColor(ids[6]);
            primary = context.getColor(ids[7]);
            onPrimary = context.getColor(ids[8]);
            primaryContainer = context.getColor(ids[9]);
            onPrimaryContainer = context.getColor(ids[10]);
            secondaryContainer = context.getColor(ids[11]);
            onSecondaryContainer = context.getColor(ids[12]);
            outline = context.getColor(ids[13]);
            outlineVariant = context.getColor(ids[14]);
            ripple = context.getColor(ids[15]);
        }
    }

    public static Palette palette(Context context, Mode mode) {
        int[] ids;
        switch (mode == null ? Mode.IDLE : mode) {
            case LOW:
                ids = new int[]{
                        R.color.red_background, R.color.red_surface, R.color.red_surface_container,
                        R.color.red_surface_container_high, R.color.red_surface_variant,
                        R.color.red_on_surface, R.color.red_on_surface_variant,
                        R.color.red_primary, R.color.red_on_primary, R.color.red_primary_container,
                        R.color.red_on_primary_container, R.color.red_secondary_container,
                        R.color.red_on_secondary_container, R.color.red_outline,
                        R.color.red_outline_variant, R.color.red_ripple
                };
                break;
            case CHARGING:
                ids = new int[]{
                        R.color.green_background, R.color.green_surface, R.color.green_surface_container,
                        R.color.green_surface_container_high, R.color.green_surface_variant,
                        R.color.green_on_surface, R.color.green_on_surface_variant,
                        R.color.green_primary, R.color.green_on_primary, R.color.green_primary_container,
                        R.color.green_on_primary_container, R.color.green_secondary_container,
                        R.color.green_on_secondary_container, R.color.green_outline,
                        R.color.green_outline_variant, R.color.green_ripple
                };
                break;
            case IDLE:
            default:
                ids = new int[]{
                        R.color.gray_background, R.color.gray_surface, R.color.gray_surface_container,
                        R.color.gray_surface_container_high, R.color.gray_surface_variant,
                        R.color.gray_on_surface, R.color.gray_on_surface_variant,
                        R.color.gray_primary, R.color.gray_on_primary, R.color.gray_primary_container,
                        R.color.gray_on_primary_container, R.color.gray_secondary_container,
                        R.color.gray_on_secondary_container, R.color.gray_outline,
                        R.color.gray_outline_variant, R.color.gray_ripple
                };
                break;
        }
        return new Palette(context, ids);
    }
}
