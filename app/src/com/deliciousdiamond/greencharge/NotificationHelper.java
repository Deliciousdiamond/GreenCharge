package com.deliciousdiamond.greencharge;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/** Notification channels and notification builders. */
public final class NotificationHelper {
    public static final String CHANNEL_MONITOR = "charging_monitor";
    public static final String CHANNEL_ALERTS = "charging_alerts";
    public static final int ID_MONITOR = 1001;
    public static final int ID_TARGET = 1002;
    public static final int ID_TEMP = 1003;

    private NotificationHelper() {
    }

    public static void ensureChannels(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        if (manager.getNotificationChannel(CHANNEL_MONITOR) == null) {
            NotificationChannel monitor = new NotificationChannel(
                    CHANNEL_MONITOR,
                    context.getString(R.string.channel_monitor_name),
                    NotificationManager.IMPORTANCE_LOW);
            monitor.setDescription(context.getString(R.string.channel_monitor_desc));
            monitor.setShowBadge(false);
            monitor.enableVibration(false);
            monitor.setSound(null, null);
            manager.createNotificationChannel(monitor);
        }
        if (manager.getNotificationChannel(CHANNEL_ALERTS) == null) {
            NotificationChannel alerts = new NotificationChannel(
                    CHANNEL_ALERTS,
                    context.getString(R.string.channel_alerts_name),
                    NotificationManager.IMPORTANCE_HIGH);
            alerts.setDescription(context.getString(R.string.channel_alerts_desc));
            alerts.enableVibration(true);
            manager.createNotificationChannel(alerts);
        }
    }

    public static boolean notificationsEnabled(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return manager != null && manager.areNotificationsEnabled();
    }

    public static Notification buildMonitorNotification(Context context, BatterySnapshot snapshot,
                                                          SessionStore.Session active) {
        int percent = snapshot == null ? 0 : snapshot.percent;
        String title;
        String text;
        if (snapshot == null) {
            title = context.getString(R.string.app_name);
            text = context.getString(R.string.notif_monitoring);
        } else if (snapshot.isPlugged() && snapshot.isFull()) {
            title = context.getString(R.string.notif_title_full, percent);
            text = context.getString(R.string.notif_full_text);
        } else if (snapshot.isChargingNow()) {
            title = context.getString(R.string.notif_title_charging, percent);
            text = buildChargingText(context, snapshot, active);
        } else if (snapshot.isPlugged()) {
            title = context.getString(R.string.notif_title_plugged, percent);
            text = buildChargingText(context, snapshot, active);
        } else {
            title = context.getString(R.string.app_name);
            text = context.getString(R.string.notif_monitoring);
        }

        return new Notification.Builder(context, CHANNEL_MONITOR)
                .setSmallIcon(R.drawable.ic_stat_bolt)
                .setColor(context.getColor(R.color.brand_green))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, 10))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build();
    }

    private static String buildChargingText(Context context, BatterySnapshot snapshot,
                                             SessionStore.Session active) {
        List<String> parts = new ArrayList<>();
        if (!Float.isNaN(snapshot.powerW) && snapshot.powerW > 0f) {
            parts.add(context.getString(R.string.notif_power, Formats.power(snapshot.powerW)));
        }
        if (!Float.isNaN(snapshot.tempC)) {
            parts.add(context.getString(R.string.notif_temp, Formats.temp(snapshot.tempC)));
        }
        int minutes = snapshot.estimateMinutesToFull(active);
        if (minutes > 0) {
            parts.add(context.getString(R.string.notif_estimate,
                    Formats.estimateShort(context, minutes)));
        }
        if (parts.isEmpty()) {
            return context.getString(R.string.notif_monitoring);
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                builder.append(" · ");
            }
            builder.append(parts.get(i));
        }
        return builder.toString();
    }

    public static void notifyTarget(Context context, int targetPercent) {
        String title;
        String text;
        if (targetPercent >= 100) {
            title = context.getString(R.string.notif_target_100_title);
            text = context.getString(R.string.notif_target_100_text);
        } else {
            title = context.getString(R.string.notif_target_title, targetPercent);
            text = context.getString(R.string.notif_target_text);
        }
        Notification notification = new Notification.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_bolt)
                .setColor(context.getColor(R.color.brand_green))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, 20))
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .build();
        notifySafely(context, ID_TARGET, notification);
    }

    public static void notifyTemp(Context context, float tempC) {
        String text = context.getString(R.string.notif_temp_text, Formats.tempNumber(tempC));
        Notification notification = new Notification.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_bolt)
                .setColor(context.getColor(R.color.brand_green))
                .setContentTitle(context.getString(R.string.notif_temp_title))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, 21))
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .build();
        notifySafely(context, ID_TEMP, notification);
    }

    private static void notifySafely(Context context, int id, Notification notification) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        try {
            manager.notify(id, notification);
        } catch (SecurityException ignored) {
            // The user may have disabled notifications; monitoring still continues.
        }
    }

    private static PendingIntent contentIntent(Context context, int requestCode) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, requestCode, intent, flags);
    }
}
