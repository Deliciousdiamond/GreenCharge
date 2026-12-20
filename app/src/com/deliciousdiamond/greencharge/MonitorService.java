package com.deliciousdiamond.greencharge;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;

/**
 * Keeps the lightweight charging monitor alive while a charger is connected.
 * It owns session recording, power-saving sync and charging reminders.
 */
public class MonitorService extends Service {
    private static final String TAG = "GreenChargeService";
    private static final long TICK_MS = 60_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean receiverRegistered;
    private boolean stopping;
    private String lastTitle;
    private String lastText;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!stopping) {
                handleSnapshot(BatterySnapshot.read(MonitorService.this));
            }
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) {
                return;
            }
            String action = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                handleSnapshot(BatterySnapshot.fromIntent(MonitorService.this, intent));
            } else if (Intent.ACTION_POWER_CONNECTED.equals(action)
                    || Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
                handleSnapshot(BatterySnapshot.read(MonitorService.this));
            }
        }
    };

    public static void start(Context context) {
        try {
            Intent intent = new Intent(context, MonitorService.class);
            context.startForegroundService(intent);
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to start charging monitor", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationHelper.ensureChannels(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!receiverRegistered) {
            BatterySnapshot initial = BatterySnapshot.read(this);
            Notification notification =
                    NotificationHelper.buildMonitorNotification(this, initial, SessionStore.getActive(this));
            startForeground(NotificationHelper.ID_MONITOR, notification);
            lastTitle = charSequence(notification.extras.getCharSequence(Notification.EXTRA_TITLE));
            lastText = charSequence(notification.extras.getCharSequence(Notification.EXTRA_TEXT));

            receiverRegistered = true;
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_BATTERY_CHANGED);
            filter.addAction(Intent.ACTION_POWER_CONNECTED);
            filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
            try {
                // The sticky battery broadcast calls onReceive immediately.
                registerReceiver(batteryReceiver, filter);
            } catch (RuntimeException e) {
                Log.w(TAG, "Battery receiver registration failed", e);
                receiverRegistered = false;
                handleSnapshot(BatterySnapshot.read(this));
            }
        } else {
            // A fresh start request means charging may have resumed before the
            // previous stopSelf() completed. Keep the instance alive.
            stopping = false;
            handleSnapshot(BatterySnapshot.read(this));
        }
        return START_STICKY;
    }

    private void handleSnapshot(BatterySnapshot snapshot) {
        if (stopping) {
            return;
        }
        if (!snapshot.isPlugged()) {
            handleUnplugged(snapshot);
            return;
        }

        boolean hadActive = SessionStore.hasActive(this);
        SessionStore.ensureActive(this, snapshot);
        if (!hadActive) {
            ReminderPrefs.resetSessionFlags(this);
        }
        SessionStore.Session active = SessionStore.recordTick(this, snapshot);
        if (OptimizeManager.isPureModeActive(this) && snapshot.isFull()) {
            // The pure-mode Activity also notices full charge, but this keeps
            // the override from lingering when it is in the background.
            OptimizeManager.setPureModeActive(this, false);
        }
        OptimizeManager.sync(this, snapshot);
        evaluateReminders(snapshot);
        updateMonitorNotification(snapshot, active);
        scheduleNextTick();
    }

    private void handleUnplugged(BatterySnapshot snapshot) {
        stopping = true;
        handler.removeCallbacks(tickRunnable);
        SessionStore.finalizeActive(this, snapshot);
        ReminderPrefs.resetSessionFlags(this);
        OptimizeManager.setPureModeActive(this, false);
        OptimizeManager.sync(this, snapshot);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void evaluateReminders(BatterySnapshot snapshot) {
        if (!NotificationHelper.notificationsEnabled(this)) {
            return;
        }
        int target = ReminderPrefs.getTargetPercent(this);
        if (ReminderPrefs.isTargetEnabled(this) && !ReminderPrefs.wasTargetNotified(this)
                && snapshot.percent >= target) {
            NotificationHelper.notifyTarget(this, target);
            ReminderPrefs.setTargetNotified(this);
        }
        if (ReminderPrefs.isTempEnabled(this) && !ReminderPrefs.wasTempNotified(this)
                && !Float.isNaN(snapshot.tempC) && snapshot.tempC >= ReminderPrefs.TEMP_ALERT_C) {
            NotificationHelper.notifyTemp(this, snapshot.tempC);
            ReminderPrefs.setTempNotified(this);
        }
    }

    private void updateMonitorNotification(BatterySnapshot snapshot, SessionStore.Session active) {
        Notification notification = NotificationHelper.buildMonitorNotification(this, snapshot, active);
        String title = charSequence(notification.extras.getCharSequence(Notification.EXTRA_TITLE));
        String text = charSequence(notification.extras.getCharSequence(Notification.EXTRA_TEXT));
        if (TextUtils.equals(title, lastTitle) && TextUtils.equals(text, lastText)) {
            return;
        }
        lastTitle = title;
        lastText = text;
        NotificationManager manager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            try {
                manager.notify(NotificationHelper.ID_MONITOR, notification);
            } catch (SecurityException e) {
                Log.w(TAG, "Unable to update monitor notification", e);
            }
        }
    }

    private void scheduleNextTick() {
        handler.removeCallbacks(tickRunnable);
        handler.postDelayed(tickRunnable, TICK_MS);
    }

    private static String charSequence(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (OptimizeManager.isPureModeActive(this)) {
            OptimizeManager.setPureModeActive(this, false);
            OptimizeManager.sync(this, BatterySnapshot.read(this));
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        stopping = true;
        handler.removeCallbacks(tickRunnable);
        if (receiverRegistered) {
            receiverRegistered = false;
            try {
                unregisterReceiver(batteryReceiver);
            } catch (IllegalArgumentException ignored) {
                // Already unregistered.
            }
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
