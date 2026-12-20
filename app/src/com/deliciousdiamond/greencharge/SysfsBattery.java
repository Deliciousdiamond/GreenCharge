package com.deliciousdiamond.greencharge;

import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

/**
 * Optional, read-only fallback for charge-counter information that some
 * BatteryManager implementations do not expose. Values are cached briefly so
 * the UI can refresh every second without touching sysfs each time. All
 * failures are ignored; the battery slope estimate in BatterySnapshot remains
 * available when sysfs is not readable in the app's SELinux domain.
 */
final class SysfsBattery {
    private static final String BASE = "/sys/class/power_supply/battery/";
    private static final long CACHE_MS = 30_000L;
    private static final Object LOCK = new Object();
    private static long lastRead;
    private static int cachedChargeUah;
    private static int cachedFullUah;

    private SysfsBattery() {
    }

    static void fill(BatterySnapshot snapshot) {
        if (snapshot.chargeCounterUah > 0) {
            // The public property plus the percentage is enough for an estimate.
            return;
        }
        refresh();
        int charge;
        int full;
        synchronized (LOCK) {
            charge = cachedChargeUah;
            full = cachedFullUah;
        }
        if (snapshot.chargeCounterUah <= 0 && charge > 0) {
            snapshot.chargeCounterUah = charge;
        }
        if (snapshot.fullChargeUah <= 0 && full > 0) {
            snapshot.fullChargeUah = full;
        }
    }

    private static void refresh() {
        long now = SystemClock.elapsedRealtime();
        synchronized (LOCK) {
            if (lastRead != 0L && now - lastRead < CACHE_MS) {
                return;
            }
            lastRead = now;
            int charge = readInt(BASE + "charge_counter");
            if (charge <= 0) {
                charge = readInt(BASE + "charge_now");
            }
            int full = readInt(BASE + "charge_full");
            if (full <= 0) {
                full = readInt(BASE + "charge_full_design");
            }
            if (full >= 500_000 && full <= 30_000_000) {
                cachedFullUah = full;
            } else {
                cachedFullUah = 0;
            }
            if (charge > 0 && charge <= 30_000_000) {
                cachedChargeUah = charge;
            } else {
                cachedChargeUah = 0;
            }
        }
    }

    private static int readInt(String path) {
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            String line = reader.readLine();
            if (line == null) {
                return 0;
            }
            return Integer.parseInt(line.trim());
        } catch (IOException | SecurityException | NumberFormatException e) {
            return 0;
        }
    }
}
