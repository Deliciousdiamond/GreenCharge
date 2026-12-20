package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.content.SharedPreferences;

/** User choices and per-session state for charging reminders. */
public final class ReminderPrefs {
    public static final float TEMP_ALERT_C = 42f;

    private static final String PREFS = "greencharge_reminders";
    private static final String KEY_TARGET_ON = "target_on";
    private static final String KEY_TARGET_PERCENT = "target_percent";
    private static final String KEY_TEMP_ON = "temp_on";
    private static final String KEY_TARGET_NOTIFIED = "target_notified";
    private static final String KEY_TEMP_NOTIFIED = "temp_notified";

    private ReminderPrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isTargetEnabled(Context context) {
        return prefs(context).getBoolean(KEY_TARGET_ON, true);
    }

    public static void setTargetEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_TARGET_ON, enabled)
                .putBoolean(KEY_TARGET_NOTIFIED, false)
                .apply();
    }

    public static int getTargetPercent(Context context) {
        int value = prefs(context).getInt(KEY_TARGET_PERCENT, 80);
        return (value == 80 || value == 90 || value == 100) ? value : 80;
    }

    public static void setTargetPercent(Context context, int percent) {
        if (percent == 80 || percent == 90 || percent == 100) {
            prefs(context).edit()
                    .putInt(KEY_TARGET_PERCENT, percent)
                    .putBoolean(KEY_TARGET_NOTIFIED, false)
                    .apply();
        }
    }

    public static boolean isTempEnabled(Context context) {
        return prefs(context).getBoolean(KEY_TEMP_ON, true);
    }

    public static void setTempEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(KEY_TEMP_ON, enabled)
                .putBoolean(KEY_TEMP_NOTIFIED, false)
                .apply();
    }

    public static void resetSessionFlags(Context context) {
        prefs(context).edit()
                .putBoolean(KEY_TARGET_NOTIFIED, false)
                .putBoolean(KEY_TEMP_NOTIFIED, false)
                .apply();
    }

    public static boolean wasTargetNotified(Context context) {
        return prefs(context).getBoolean(KEY_TARGET_NOTIFIED, false);
    }

    public static void setTargetNotified(Context context) {
        prefs(context).edit().putBoolean(KEY_TARGET_NOTIFIED, true).apply();
    }

    public static boolean wasTempNotified(Context context) {
        return prefs(context).getBoolean(KEY_TEMP_NOTIFIED, false);
    }

    public static void setTempNotified(Context context) {
        prefs(context).edit().putBoolean(KEY_TEMP_NOTIFIED, true).apply();
    }
}
