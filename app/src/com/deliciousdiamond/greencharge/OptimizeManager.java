package com.deliciousdiamond.greencharge;

import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies the user's charging power-saving choices using only settings that
 * Android exposes to ordinary apps. Every change is remembered and restored
 * when charging ends, the mode is disabled, or the app is opened unplugged.
 */
public final class OptimizeManager {
    private static final String TAG = "GreenChargeOpt";
    private static final String PREFS = "greencharge_optimize";
    private static final Object LOCK = new Object();

    public static final int MIN_BRIGHTNESS = 5;
    public static final int MAX_BRIGHTNESS = 50;
    public static final int DEFAULT_BRIGHTNESS = 25;
    public static final int[] TIMEOUT_OPTIONS = new int[]{5, 15, 30, 60};
    public static final int DEFAULT_TIMEOUT = 30;

    private static final String KEY_MASTER = "master";
    private static final String KEY_PURE_ACTIVE = "pure_active";
    private static final String KEY_DIM = "dim";
    private static final String KEY_BRIGHTNESS = "brightness";
    private static final String KEY_TIMEOUT_ON = "timeout_on";
    private static final String KEY_TIMEOUT_SECONDS = "timeout_seconds";
    private static final String KEY_DND = "dnd";
    private static final String KEY_SYNC = "sync";
    private static final String KEY_QUIET = "quiet";

    private static final String KEY_ACTIVE_DIM = "active_dim";
    private static final String KEY_ACTIVE_TIMEOUT = "active_timeout";
    private static final String KEY_ACTIVE_DND = "active_dnd";
    private static final String KEY_ACTIVE_SYNC = "active_sync";
    private static final String KEY_ACTIVE_QUIET = "active_quiet";
    private static final String KEY_ORIG_BRIGHTNESS = "orig_brightness";
    private static final String KEY_ORIG_BRIGHTNESS_MODE = "orig_brightness_mode";
    private static final String KEY_ORIG_TIMEOUT = "orig_timeout";
    private static final String KEY_ORIG_DND = "orig_dnd_filter";
    private static final String KEY_APPLIED_BRIGHTNESS = "applied_brightness";
    private static final String KEY_APPLIED_TIMEOUT = "applied_timeout";
    private static final String KEY_ORIG_SYNC = "orig_sync";
    private static final String KEY_ORIG_HAPTIC = "orig_haptic";
    private static final String KEY_ORIG_SOUND = "orig_sound";

    private OptimizeManager() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------------
    // User choices
    // ---------------------------------------------------------------------

    public static boolean isMasterEnabled(Context context) {
        return prefs(context).getBoolean(KEY_MASTER, false);
    }

    public static void setMasterEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_MASTER, enabled).apply();
    }

    /** Pure charging mode is a temporary override that outranks the normal mode. */
    public static boolean isPureModeActive(Context context) {
        return prefs(context).getBoolean(KEY_PURE_ACTIVE, false);
    }

    public static void setPureModeActive(Context context, boolean active) {
        prefs(context).edit().putBoolean(KEY_PURE_ACTIVE, active).apply();
    }

    public static boolean isDimEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DIM, true);
    }

    public static void setDimEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_DIM, enabled).apply();
    }

    public static int getBrightness(Context context) {
        int value = prefs(context).getInt(KEY_BRIGHTNESS, DEFAULT_BRIGHTNESS);
        return Math.max(MIN_BRIGHTNESS, Math.min(MAX_BRIGHTNESS, value));
    }

    public static void setBrightness(Context context, int percent) {
        int value = Math.max(MIN_BRIGHTNESS, Math.min(MAX_BRIGHTNESS, percent));
        prefs(context).edit().putInt(KEY_BRIGHTNESS, value).apply();
    }

    public static boolean isTimeoutEnabled(Context context) {
        return prefs(context).getBoolean(KEY_TIMEOUT_ON, true);
    }

    public static void setTimeoutEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_TIMEOUT_ON, enabled).apply();
    }

    public static int getTimeoutSeconds(Context context) {
        int value = prefs(context).getInt(KEY_TIMEOUT_SECONDS, DEFAULT_TIMEOUT);
        for (int option : TIMEOUT_OPTIONS) {
            if (option == value) {
                return value;
            }
        }
        return DEFAULT_TIMEOUT;
    }

    public static void setTimeoutSeconds(Context context, int seconds) {
        if (seconds == 5 || seconds == 15 || seconds == 30 || seconds == 60) {
            prefs(context).edit().putInt(KEY_TIMEOUT_SECONDS, seconds).apply();
        }
    }

    public static boolean isDndEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DND, false);
    }

    public static void setDndEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_DND, enabled).apply();
    }

    public static boolean isSyncEnabled(Context context) {
        return prefs(context).getBoolean(KEY_SYNC, true);
    }

    public static void setSyncEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_SYNC, enabled).apply();
    }

    public static boolean isQuietEnabled(Context context) {
        return prefs(context).getBoolean(KEY_QUIET, true);
    }

    public static void setQuietEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_QUIET, enabled).apply();
    }

    // ---------------------------------------------------------------------
    // Permissions
    // ---------------------------------------------------------------------

    public static boolean canWriteSettings(Context context) {
        return Settings.System.canWrite(context);
    }

    public static boolean hasDndAccess(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return manager != null && manager.isNotificationPolicyAccessGranted();
    }

    public static boolean openWriteSettings(Context context) {
        return startSettings(context,
                new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + context.getPackageName())));
    }

    public static boolean openDndAccess(Context context) {
        return startSettings(context, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
    }

    public static boolean openBatterySaver(Context context) {
        return startSettings(context, new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS));
    }

    public static boolean openNotificationSettings(Context context) {
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        if (startSettings(context, intent)) {
            return true;
        }
        return startSettings(context, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.getPackageName())));
    }

    private static boolean startSettings(Context context, Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w(TAG, "Settings page is unavailable: " + intent.getAction(), e);
            return false;
        }
    }

    // ---------------------------------------------------------------------
    // Apply / restore
    // ---------------------------------------------------------------------

    /** Aligns system settings with the current power state and permissions. */
    public static void sync(Context context, BatterySnapshot snapshot) {
        synchronized (LOCK) {
            SharedPreferences p = prefs(context);
            boolean pure = p.getBoolean(KEY_PURE_ACTIVE, false);
            boolean desired = (pure || p.getBoolean(KEY_MASTER, false))
                    && snapshot != null && snapshot.isPlugged();
            boolean canWrite = canWriteSettings(context);
            boolean dimWanted = desired && canWrite && (pure || p.getBoolean(KEY_DIM, true));
            boolean timeoutWanted = desired && canWrite
                    && (pure || p.getBoolean(KEY_TIMEOUT_ON, true));
            boolean syncWanted = desired && (pure || p.getBoolean(KEY_SYNC, true));
            boolean quietWanted = desired && canWrite && (pure || p.getBoolean(KEY_QUIET, true));
            boolean dndWanted = desired && hasDndAccess(context)
                    && (pure || p.getBoolean(KEY_DND, false));
            int brightness = pure ? MIN_BRIGHTNESS : getBrightness(context);
            int timeoutSeconds = pure ? 5 : getTimeoutSeconds(context);

            if (dimWanted) {
                applyDim(context, p, brightness);
            } else {
                restoreDim(context, p);
            }
            if (timeoutWanted) {
                applyTimeout(context, p, timeoutSeconds);
            } else {
                restoreTimeout(context, p);
            }
            if (syncWanted) {
                applySync(p);
            } else {
                restoreSync(p);
            }
            if (quietWanted) {
                applyQuiet(context, p);
            } else {
                restoreQuiet(context, p);
            }
            if (dndWanted) {
                applyDnd(context, p);
            } else {
                restoreDnd(context, p);
            }
        }
    }

    /** Restores anything this app changed, regardless of the mode switch. */
    public static void restoreAll(Context context) {
        synchronized (LOCK) {
            SharedPreferences p = prefs(context);
            restoreDim(context, p);
            restoreTimeout(context, p);
            restoreSync(p);
            restoreQuiet(context, p);
            restoreDnd(context, p);
        }
    }

    public static boolean hasActiveChanges(Context context) {
        SharedPreferences p = prefs(context);
        return p.getBoolean(KEY_ACTIVE_DIM, false)
                || p.getBoolean(KEY_ACTIVE_TIMEOUT, false)
                || p.getBoolean(KEY_ACTIVE_SYNC, false)
                || p.getBoolean(KEY_ACTIVE_QUIET, false)
                || p.getBoolean(KEY_ACTIVE_DND, false);
    }

    /** A short description such as "亮度 25% · 锁屏 30 秒" for active changes. */
    public static String getActiveSummary(Context context) {
        SharedPreferences p = prefs(context);
        List<String> parts = new ArrayList<>();
        if (p.getBoolean(KEY_ACTIVE_DIM, false)) {
            parts.add(context.getString(R.string.opt_active_dim,
                    p.getInt(KEY_APPLIED_BRIGHTNESS, getBrightness(context))));
        }
        if (p.getBoolean(KEY_ACTIVE_TIMEOUT, false)) {
            parts.add(context.getString(R.string.opt_active_timeout,
                    p.getInt(KEY_APPLIED_TIMEOUT, getTimeoutSeconds(context))));
        }
        if (p.getBoolean(KEY_ACTIVE_SYNC, false)) {
            parts.add(context.getString(R.string.opt_active_sync));
        }
        if (p.getBoolean(KEY_ACTIVE_QUIET, false)) {
            parts.add(context.getString(R.string.opt_active_quiet));
        }
        if (p.getBoolean(KEY_ACTIVE_DND, false)) {
            parts.add(context.getString(R.string.opt_active_dnd));
        }
        StringBuilder builder = new StringBuilder();
        String separator = context.getString(R.string.opt_sep);
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                builder.append(separator);
            }
            builder.append(parts.get(i));
        }
        return builder.toString();
    }

    private static void applyDim(Context context, SharedPreferences p, int targetPercent) {
        int target = Math.max(MIN_BRIGHTNESS, Math.min(MAX_BRIGHTNESS, targetPercent));
        boolean active = p.getBoolean(KEY_ACTIVE_DIM, false);
        if (active && p.getInt(KEY_APPLIED_BRIGHTNESS, -1) == target) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        try {
            if (!active) {
                int original = Settings.System.getInt(resolver,
                        Settings.System.SCREEN_BRIGHTNESS, 128);
                int originalMode = Settings.System.getInt(resolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
                p.edit()
                        .putInt(KEY_ORIG_BRIGHTNESS, original)
                        .putInt(KEY_ORIG_BRIGHTNESS_MODE, originalMode)
                        .putBoolean(KEY_ACTIVE_DIM, true)
                        .putInt(KEY_APPLIED_BRIGHTNESS, target)
                        .commit();
            }
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            int value = Math.max(1, Math.min(255, Math.round(target * 255f / 100f)));
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, value);
            if (p.getInt(KEY_APPLIED_BRIGHTNESS, -1) != target) {
                p.edit().putInt(KEY_APPLIED_BRIGHTNESS, target).apply();
            }
            Log.d(TAG, "Brightness set to " + target + "% while charging");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot adjust brightness without WRITE_SETTINGS", e);
        }
    }

    private static void restoreDim(Context context, SharedPreferences p) {
        if (!p.getBoolean(KEY_ACTIVE_DIM, false)) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        try {
            int original = p.getInt(KEY_ORIG_BRIGHTNESS, 128);
            int originalMode = p.getInt(KEY_ORIG_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, original);
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, originalMode);
            p.edit()
                    .putBoolean(KEY_ACTIVE_DIM, false)
                    .remove(KEY_ORIG_BRIGHTNESS)
                    .remove(KEY_ORIG_BRIGHTNESS_MODE)
                    .remove(KEY_APPLIED_BRIGHTNESS)
                    .apply();
            Log.d(TAG, "Brightness restored");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot restore brightness without WRITE_SETTINGS", e);
        }
    }

    private static void applyTimeout(Context context, SharedPreferences p, int seconds) {
        boolean active = p.getBoolean(KEY_ACTIVE_TIMEOUT, false);
        if (active && p.getInt(KEY_APPLIED_TIMEOUT, -1) == seconds) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        try {
            if (!active) {
                int original = Settings.System.getInt(resolver,
                        Settings.System.SCREEN_OFF_TIMEOUT, 30_000);
                p.edit()
                        .putInt(KEY_ORIG_TIMEOUT, original)
                        .putBoolean(KEY_ACTIVE_TIMEOUT, true)
                        .putInt(KEY_APPLIED_TIMEOUT, seconds)
                        .commit();
            }
            Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, seconds * 1000);
            if (p.getInt(KEY_APPLIED_TIMEOUT, -1) != seconds) {
                p.edit().putInt(KEY_APPLIED_TIMEOUT, seconds).apply();
            }
            Log.d(TAG, "Screen timeout set to " + seconds + "s while charging");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot adjust screen timeout without WRITE_SETTINGS", e);
        }
    }

    private static void restoreTimeout(Context context, SharedPreferences p) {
        if (!p.getBoolean(KEY_ACTIVE_TIMEOUT, false)) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        try {
            int original = p.getInt(KEY_ORIG_TIMEOUT, 30_000);
            Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, original);
            p.edit()
                    .putBoolean(KEY_ACTIVE_TIMEOUT, false)
                    .remove(KEY_ORIG_TIMEOUT)
                    .remove(KEY_APPLIED_TIMEOUT)
                    .apply();
            Log.d(TAG, "Screen timeout restored");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot restore screen timeout without WRITE_SETTINGS", e);
        }
    }

    private static void applySync(SharedPreferences p) {
        if (p.getBoolean(KEY_ACTIVE_SYNC, false)) {
            return;
        }
        try {
            boolean original = ContentResolver.getMasterSyncAutomatically();
            p.edit()
                    .putBoolean(KEY_ORIG_SYNC, original)
                    .putBoolean(KEY_ACTIVE_SYNC, true)
                    .commit();
            ContentResolver.setMasterSyncAutomatically(false);
            Log.d(TAG, "Automatic account sync paused while charging");
        } catch (SecurityException e) {
            p.edit()
                    .putBoolean(KEY_ACTIVE_SYNC, false)
                    .remove(KEY_ORIG_SYNC)
                    .apply();
            Log.w(TAG, "Cannot pause automatic sync", e);
        }
    }

    private static void restoreSync(SharedPreferences p) {
        if (!p.getBoolean(KEY_ACTIVE_SYNC, false)) {
            return;
        }
        try {
            boolean original = p.getBoolean(KEY_ORIG_SYNC, true);
            ContentResolver.setMasterSyncAutomatically(original);
            Log.d(TAG, "Automatic account sync restored");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot restore automatic sync", e);
        } finally {
            p.edit()
                    .putBoolean(KEY_ACTIVE_SYNC, false)
                    .remove(KEY_ORIG_SYNC)
                    .apply();
        }
    }

    private static void applyQuiet(Context context, SharedPreferences p) {
        if (p.getBoolean(KEY_ACTIVE_QUIET, false)) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        try {
            int haptic = Settings.System.getInt(resolver,
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1);
            int sound = Settings.System.getInt(resolver,
                    Settings.System.SOUND_EFFECTS_ENABLED, 1);
            p.edit()
                    .putInt(KEY_ORIG_HAPTIC, haptic)
                    .putInt(KEY_ORIG_SOUND, sound)
                    .putBoolean(KEY_ACTIVE_QUIET, true)
                    .commit();
            Settings.System.putInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0);
            Settings.System.putInt(resolver, Settings.System.SOUND_EFFECTS_ENABLED, 0);
            Log.d(TAG, "Haptic feedback and system sound effects disabled while charging");
        } catch (SecurityException e) {
            p.edit()
                    .putBoolean(KEY_ACTIVE_QUIET, false)
                    .remove(KEY_ORIG_HAPTIC)
                    .remove(KEY_ORIG_SOUND)
                    .apply();
            Log.w(TAG, "Cannot disable haptic/system sound effects without WRITE_SETTINGS", e);
        }
    }

    private static void restoreQuiet(Context context, SharedPreferences p) {
        if (!p.getBoolean(KEY_ACTIVE_QUIET, false)) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        try {
            int haptic = p.getInt(KEY_ORIG_HAPTIC, 1);
            int sound = p.getInt(KEY_ORIG_SOUND, 1);
            Settings.System.putInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, haptic);
            Settings.System.putInt(resolver, Settings.System.SOUND_EFFECTS_ENABLED, sound);
            p.edit()
                    .putBoolean(KEY_ACTIVE_QUIET, false)
                    .remove(KEY_ORIG_HAPTIC)
                    .remove(KEY_ORIG_SOUND)
                    .apply();
            Log.d(TAG, "Haptic feedback and system sound effects restored");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot restore haptic/system sound effects without WRITE_SETTINGS", e);
        }
    }

    private static void applyDnd(Context context, SharedPreferences p) {
        if (p.getBoolean(KEY_ACTIVE_DND, false)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        try {
            int previous = manager.getCurrentInterruptionFilter();
            p.edit()
                    .putInt(KEY_ORIG_DND, previous)
                    .putBoolean(KEY_ACTIVE_DND, true)
                    .commit();
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
            Log.d(TAG, "Do Not Disturb enabled while charging");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot enable Do Not Disturb without policy access", e);
        }
    }

    private static void restoreDnd(Context context, SharedPreferences p) {
        if (!p.getBoolean(KEY_ACTIVE_DND, false)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        int previous = p.getInt(KEY_ORIG_DND, NotificationManager.INTERRUPTION_FILTER_ALL);
        try {
            if (manager != null) {
                int filter = previous >= NotificationManager.INTERRUPTION_FILTER_ALL
                        && previous <= NotificationManager.INTERRUPTION_FILTER_ALARMS
                        ? previous : NotificationManager.INTERRUPTION_FILTER_ALL;
                manager.setInterruptionFilter(filter);
            }
            Log.d(TAG, "Do Not Disturb restored");
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot restore Do Not Disturb without policy access", e);
        } finally {
            p.edit()
                    .putBoolean(KEY_ACTIVE_DND, false)
                    .remove(KEY_ORIG_DND)
                    .apply();
        }
    }
}
