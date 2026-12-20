package com.deliciousdiamond.greencharge;

import android.content.Context;

import java.util.Locale;

/** Human-readable formatting shared by the UI and notifications. */
public final class Formats {
    private Formats() {
    }

    private static boolean valid(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    public static String power(float watts) {
        if (!valid(watts) || watts < 0f) {
            return "—";
        }
        String number = watts >= 10f
                ? String.format(Locale.US, "%.1f", watts)
                : String.format(Locale.US, "%.2f", watts);
        return number + " W";
    }

    public static String temp(float celsius) {
        if (!valid(celsius)) {
            return "—";
        }
        return String.format(Locale.US, "%.1f°C", celsius);
    }

    public static String tempNumber(float celsius) {
        if (!valid(celsius)) {
            return "—";
        }
        return String.format(Locale.US, "%.1f", celsius);
    }

    public static String voltage(float volts) {
        if (!valid(volts) || volts <= 0f) {
            return "—";
        }
        return String.format(Locale.US, "%.2f V", volts);
    }

    public static String current(float milliamps) {
        if (!valid(milliamps) || milliamps <= 0f) {
            return "—";
        }
        if (milliamps >= 1000f) {
            return String.format(Locale.US, "%.2f A", milliamps / 1000f);
        }
        return String.format(Locale.US, "%.0f mA", milliamps);
    }

    public static String estimateShort(Context context, int minutes) {
        if (minutes <= 0) {
            return context.getString(R.string.value_full);
        }
        int hours = minutes / 60;
        int mins = minutes % 60;
        if (hours > 0 && mins > 0) {
            return context.getString(R.string.estimate_hm_short, hours, mins);
        }
        if (hours > 0) {
            return context.getString(R.string.estimate_h_short, hours);
        }
        return context.getString(R.string.estimate_m_short, mins);
    }

    public static String estimateLong(Context context, int minutes) {
        if (minutes <= 0) {
            return context.getString(R.string.value_full);
        }
        int hours = minutes / 60;
        int mins = minutes % 60;
        if (hours > 0 && mins > 0) {
            return context.getString(R.string.estimate_hm, hours, mins);
        }
        if (hours > 0) {
            return context.getString(R.string.estimate_h, hours);
        }
        return context.getString(R.string.estimate_m, mins);
    }

    public static String duration(Context context, long millis) {
        if (millis < 60_000L) {
            return context.getString(R.string.duration_lt_minute);
        }
        int totalMinutes = Math.max(1, Math.round(millis / 60_000f));
        int hours = totalMinutes / 60;
        int mins = totalMinutes % 60;
        if (hours > 0 && mins > 0) {
            return context.getString(R.string.duration_hours_minutes, hours, mins);
        }
        if (hours > 0) {
            return context.getString(R.string.duration_hours, hours);
        }
        return context.getString(R.string.duration_minutes, mins);
    }

    public static String durationCompact(Context context, long millis) {
        if (millis < 60_000L) {
            return context.getString(R.string.duration_lt_minute_compact);
        }
        int totalMinutes = Math.max(1, Math.round(millis / 60_000f));
        int hours = totalMinutes / 60;
        int mins = totalMinutes % 60;
        if (hours > 0 && mins > 0) {
            return context.getString(R.string.duration_hours_minutes_compact, hours, mins);
        }
        if (hours > 0) {
            return context.getString(R.string.duration_hours_compact, hours);
        }
        return context.getString(R.string.duration_minutes_compact, mins);
    }
}
