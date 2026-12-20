package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/** Immutable-in-practice snapshot of the battery state at one moment. */
public final class BatterySnapshot {
    public int percent;
    public int status = BatteryManager.BATTERY_STATUS_UNKNOWN;
    public int plugged;
    public int health = BatteryManager.BATTERY_HEALTH_UNKNOWN;
    public float tempC = Float.NaN;
    public float voltageV = Float.NaN;
    public float currentMa = Float.NaN;
    public float powerW = Float.NaN;
    public int chargeCounterUah;
    public int fullChargeUah;
    public String technology;
    public long timestamp;

    private BatterySnapshot() {
    }

    public boolean isPlugged() {
        return plugged != 0;
    }

    public boolean isFull() {
        return status == BatteryManager.BATTERY_STATUS_FULL || percent >= 100;
    }

    public boolean isChargingNow() {
        return isPlugged() && status == BatteryManager.BATTERY_STATUS_CHARGING;
    }

    /** Returns minutes until full, 0 when full, or -1 when it cannot be estimated. */
    public int estimateMinutesToFull(SessionStore.Session active) {
        if (!isPlugged()) {
            return -1;
        }
        if (isFull()) {
            return 0;
        }
        if (status != BatteryManager.BATTERY_STATUS_CHARGING) {
            return -1;
        }
        // Primary estimate: charge counter + present charging current.
        if (chargeCounterUah > 0 && !Float.isNaN(currentMa) && currentMa > 50f
                && percent > 0 && percent < 100) {
            double remainingMah = chargeCounterUah / 1000.0;
            double fullEstimateMah = fullChargeUah > chargeCounterUah
                    ? fullChargeUah / 1000.0
                    : remainingMah / (percent / 100.0);
            if (fullEstimateMah >= 500.0 && fullEstimateMah <= 30000.0) {
                double minutes = (fullEstimateMah - remainingMah) / (currentMa / 1000.0) * 60.0;
                if (minutes >= 0.5 && minutes <= 1440.0) {
                    return Math.max(1, (int) Math.round(minutes));
                }
            }
        }
        // Fallback: observe the percentage slope of the current session.
        if (active != null && active.samples.size() >= 2) {
            SessionStore.Sample first = active.samples.get(0);
            SessionStore.Sample last = active.samples.get(active.samples.size() - 1);
            long elapsed = last.t - first.t;
            int deltaPercent = last.pct - first.pct;
            if (elapsed >= 3 * 60_000L && deltaPercent >= 1) {
                double percentPerMinute = deltaPercent / (elapsed / 60_000.0);
                if (percentPerMinute > 0.0) {
                    double minutes = (100 - percent) / percentPerMinute;
                    if (minutes >= 1.0 && minutes <= 720.0) {
                        return (int) Math.round(minutes);
                    }
                }
            }
        }
        return -1;
    }

    public int plugLabelRes() {
        if ((plugged & BatteryManager.BATTERY_PLUGGED_AC) != 0) {
            return R.string.plug_ac;
        }
        if ((plugged & BatteryManager.BATTERY_PLUGGED_USB) != 0) {
            return R.string.plug_usb;
        }
        if ((plugged & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) {
            return R.string.plug_wireless;
        }
        return R.string.plug_other;
    }

    public int healthLabelRes() {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return R.string.health_good;
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return R.string.health_overheat;
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return R.string.health_dead;
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return R.string.health_over_voltage;
            case BatteryManager.BATTERY_HEALTH_COLD:
                return R.string.health_cold;
            default:
                return R.string.health_unknown;
        }
    }

    public static BatterySnapshot read(Context context) {
        Intent sticky = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return fromIntent(context, sticky);
    }

    public static BatterySnapshot fromIntent(Context context, Intent intent) {
        BatterySnapshot snapshot = new BatterySnapshot();
        snapshot.timestamp = System.currentTimeMillis();

        BatteryManager batteryManager = null;
        try {
            batteryManager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
        } catch (RuntimeException ignored) {
            // Extremely unusual; the sticky intent still has most data.
        }

        int level = -1;
        int scale = -1;
        if (intent != null) {
            level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            snapshot.status = intent.getIntExtra(BatteryManager.EXTRA_STATUS,
                    BatteryManager.BATTERY_STATUS_UNKNOWN);
            snapshot.plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            snapshot.health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH,
                    BatteryManager.BATTERY_HEALTH_UNKNOWN);
            snapshot.technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);

            int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (tempTenths != Integer.MIN_VALUE && tempTenths > -500 && tempTenths < 1500) {
                snapshot.tempC = tempTenths / 10f;
            }
            int millivolts = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            if (millivolts > 0 && millivolts < 20000) {
                snapshot.voltageV = millivolts / 1000f;
            }
        }

        int percent = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : -1;
        if (batteryManager != null && percent < 0) {
            try {
                percent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            } catch (RuntimeException ignored) {
                percent = -1;
            }
        }
        snapshot.percent = Math.max(0, Math.min(100, percent < 0 ? 0 : percent));

        if (batteryManager != null) {
            try {
                int current = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (current != Integer.MIN_VALUE) {
                    long absMicroAmps = Math.abs((long) current);
                    if (absMicroAmps <= 20_000_000L) {
                        snapshot.currentMa = absMicroAmps / 1000f;
                    }
                }
            } catch (RuntimeException ignored) {
                // Current is optional and not available on every device.
            }
            try {
                int counter = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
                if (counter != Integer.MIN_VALUE && counter > 0) {
                    snapshot.chargeCounterUah = counter;
                }
            } catch (RuntimeException ignored) {
                // Charge counter is optional.
            }
        }

        if (snapshot.isPlugged() && !Float.isNaN(snapshot.currentMa) && snapshot.currentMa > 0.01f
                && !Float.isNaN(snapshot.voltageV)) {
            snapshot.powerW = snapshot.currentMa / 1000f * snapshot.voltageV;
        }
        SysfsBattery.fill(snapshot);
        return snapshot;
    }
}
