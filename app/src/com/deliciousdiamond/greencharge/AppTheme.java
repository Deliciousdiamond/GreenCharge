package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.graphics.Color;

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

    // Stable role indices used by runtime theme interpolation and view-role mapping.
    public static final int ROLE_BACKGROUND = 0;
    public static final int ROLE_SURFACE = 1;
    public static final int ROLE_SURFACE_CONTAINER = 2;
    public static final int ROLE_SURFACE_CONTAINER_HIGH = 3;
    public static final int ROLE_SURFACE_VARIANT = 4;
    public static final int ROLE_ON_SURFACE = 5;
    public static final int ROLE_ON_SURFACE_VARIANT = 6;
    public static final int ROLE_PRIMARY = 7;
    public static final int ROLE_ON_PRIMARY = 8;
    public static final int ROLE_PRIMARY_CONTAINER = 9;
    public static final int ROLE_ON_PRIMARY_CONTAINER = 10;
    public static final int ROLE_SECONDARY_CONTAINER = 11;
    public static final int ROLE_ON_SECONDARY_CONTAINER = 12;
    public static final int ROLE_OUTLINE = 13;
    public static final int ROLE_OUTLINE_VARIANT = 14;
    public static final int ROLE_RIPPLE = 15;

    // Prefer foreground roles when a color appears in more than one role.
    private static final int[] ROLE_LOOKUP_ORDER = new int[]{
            ROLE_ON_SURFACE, ROLE_ON_SURFACE_VARIANT, ROLE_ON_PRIMARY,
            ROLE_PRIMARY, ROLE_ON_PRIMARY_CONTAINER, ROLE_ON_SECONDARY_CONTAINER,
            ROLE_SURFACE, ROLE_PRIMARY_CONTAINER, ROLE_SECONDARY_CONTAINER,
            ROLE_SURFACE_CONTAINER_HIGH, ROLE_SURFACE_VARIANT, ROLE_OUTLINE,
            ROLE_OUTLINE_VARIANT, ROLE_SURFACE_CONTAINER, ROLE_BACKGROUND, ROLE_RIPPLE
    };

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

        private Palette(int[] colors) {
            background = colors[0];
            surface = colors[1];
            surfaceContainer = colors[2];
            surfaceContainerHigh = colors[3];
            surfaceVariant = colors[4];
            onSurface = colors[5];
            onSurfaceVariant = colors[6];
            primary = colors[7];
            onPrimary = colors[8];
            primaryContainer = colors[9];
            onPrimaryContainer = colors[10];
            secondaryContainer = colors[11];
            onSecondaryContainer = colors[12];
            outline = colors[13];
            outlineVariant = colors[14];
            ripple = colors[15];
        }

        private Palette(Context context, int[] ids) {
            this(new int[]{
                    context.getColor(ids[0]), context.getColor(ids[1]),
                    context.getColor(ids[2]), context.getColor(ids[3]),
                    context.getColor(ids[4]), context.getColor(ids[5]),
                    context.getColor(ids[6]), context.getColor(ids[7]),
                    context.getColor(ids[8]), context.getColor(ids[9]),
                    context.getColor(ids[10]), context.getColor(ids[11]),
                    context.getColor(ids[12]), context.getColor(ids[13]),
                    context.getColor(ids[14]), context.getColor(ids[15])
            });
        }
    }

    public static int roleColor(Palette palette, int role) {
        switch (role) {
            case ROLE_BACKGROUND:
                return palette.background;
            case ROLE_SURFACE:
                return palette.surface;
            case ROLE_SURFACE_CONTAINER:
                return palette.surfaceContainer;
            case ROLE_SURFACE_CONTAINER_HIGH:
                return palette.surfaceContainerHigh;
            case ROLE_SURFACE_VARIANT:
                return palette.surfaceVariant;
            case ROLE_ON_SURFACE:
                return palette.onSurface;
            case ROLE_ON_SURFACE_VARIANT:
                return palette.onSurfaceVariant;
            case ROLE_PRIMARY:
                return palette.primary;
            case ROLE_ON_PRIMARY:
                return palette.onPrimary;
            case ROLE_PRIMARY_CONTAINER:
                return palette.primaryContainer;
            case ROLE_ON_PRIMARY_CONTAINER:
                return palette.onPrimaryContainer;
            case ROLE_SECONDARY_CONTAINER:
                return palette.secondaryContainer;
            case ROLE_ON_SECONDARY_CONTAINER:
                return palette.onSecondaryContainer;
            case ROLE_OUTLINE:
                return palette.outline;
            case ROLE_OUTLINE_VARIANT:
                return palette.outlineVariant;
            case ROLE_RIPPLE:
                return palette.ripple;
            default:
                return palette.onSurface;
        }
    }

    /** Maps a color resolved from an XML theme attribute back to its palette role. */
    public static int findRole(Palette palette, int color) {
        for (int role : ROLE_LOOKUP_ORDER) {
            if (roleColor(palette, role) == color) {
                return role;
            }
        }
        return -1;
    }

    /** Interpolates all MD3 roles so an Activity can cross-fade palettes in place. */
    public static Palette interpolate(Palette from, Palette to, float fraction) {
        if (fraction <= 0f) {
            return from;
        }
        if (fraction >= 1f) {
            return to;
        }
        int[] colors = new int[16];
        for (int role = 0; role < colors.length; role++) {
            colors[role] = mixColor(roleColor(from, role), roleColor(to, role), fraction);
        }
        return new Palette(colors);
    }

    private static int mixColor(int from, int to, float fraction) {
        return Color.argb(
                Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * fraction),
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * fraction),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * fraction),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * fraction));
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
