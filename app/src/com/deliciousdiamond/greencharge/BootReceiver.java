package com.deliciousdiamond.greencharge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Resumes monitoring after reboot, or restores settings left over from a past charge. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        // A pure-mode screen cannot survive a reboot; never leave its
        // aggressive overrides behind without the corresponding UI.
        OptimizeManager.setPureModeActive(context, false);
        BatterySnapshot snapshot = BatterySnapshot.read(context);
        if (snapshot.isPlugged()) {
            MonitorService.start(context);
        } else {
            SessionStore.reconcile(context, snapshot);
            OptimizeManager.restoreAll(context);
        }
    }
}
