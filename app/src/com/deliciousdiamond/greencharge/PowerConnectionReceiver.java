package com.deliciousdiamond.greencharge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts the foreground monitor when a charger is connected or removed. */
public class PowerConnectionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
            MonitorService.start(context);
        } else if (Intent.ACTION_POWER_DISCONNECTED.equals(action)
                && (OptimizeManager.hasActiveChanges(context) || SessionStore.hasActive(context))) {
            // The service normally handles this itself; this covers the case
            // where the process was killed while power-saving settings were active.
            MonitorService.start(context);
        }
    }
}
