package com.deliciousdiamond.greencharge;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores the ongoing charging session and the most recent finished sessions
 * as bounded JSON in SharedPreferences. Nothing leaves the device.
 */
public final class SessionStore {
    private static final String PREFS = "greencharge_sessions";
    private static final String KEY_ACTIVE = "active_session";
    private static final String KEY_FINISHED = "finished_sessions";
    private static final int MAX_FINISHED = 20;
    private static final int MAX_SAMPLES = 420;
    private static final long BASE_SAMPLE_INTERVAL_MS = 60_000L;
    private static final long LATE_SAMPLE_INTERVAL_MS = 180_000L;
    private static final int UNKNOWN_TEMP = Integer.MIN_VALUE;

    private SessionStore() {
    }

    public static final class Sample {
        public final long t;
        public final int pct;
        public final int tempTenths;
        public final int currentMa;
        public final int voltageMv;

        Sample(long t, int pct, int tempTenths, int currentMa, int voltageMv) {
            this.t = t;
            this.pct = pct;
            this.tempTenths = tempTenths;
            this.currentMa = currentMa;
            this.voltageMv = voltageMv;
        }
    }

    public static final class Session {
        public long start;
        public long end;
        public int startPct;
        public int endPct;
        public int tempMaxTenths = UNKNOWN_TEMP;
        public final List<Sample> samples = new ArrayList<>();

        public boolean isOngoing() {
            return end == 0L;
        }

        public long effectiveEnd() {
            if (end > 0L) {
                return end;
            }
            if (!samples.isEmpty()) {
                return samples.get(samples.size() - 1).t;
            }
            return start;
        }

        public long durationMillis() {
            return Math.max(0L, effectiveEnd() - start);
        }

        public float tempMaxC() {
            int max = tempMaxTenths;
            for (Sample sample : samples) {
                if (sample.tempTenths != UNKNOWN_TEMP && (max == UNKNOWN_TEMP || sample.tempTenths > max)) {
                    max = sample.tempTenths;
                }
            }
            return max == UNKNOWN_TEMP ? Float.NaN : max / 10f;
        }

        public float averagePowerW() {
            double total = 0.0;
            int count = 0;
            for (Sample sample : samples) {
                if (sample.currentMa > 50 && sample.voltageMv > 0) {
                    total += (sample.currentMa / 1000.0) * (sample.voltageMv / 1000.0);
                    count++;
                }
            }
            return count == 0 ? Float.NaN : (float) (total / count);
        }

        public int lastPercent() {
            if (!samples.isEmpty()) {
                return samples.get(samples.size() - 1).pct;
            }
            return endPct;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static Sample sampleOf(BatterySnapshot snapshot) {
        int tempTenths = Float.isNaN(snapshot.tempC) ? UNKNOWN_TEMP : Math.round(snapshot.tempC * 10f);
        int currentMa = Float.isNaN(snapshot.currentMa) ? 0 : Math.round(snapshot.currentMa);
        int voltageMv = Float.isNaN(snapshot.voltageV) ? 0 : Math.round(snapshot.voltageV * 1000f);
        return new Sample(snapshot.timestamp, snapshot.percent, tempTenths, currentMa, voltageMv);
    }

    private static void updateTempMax(Session session, Sample sample) {
        if (sample.tempTenths != UNKNOWN_TEMP
                && (session.tempMaxTenths == UNKNOWN_TEMP || sample.tempTenths > session.tempMaxTenths)) {
            session.tempMaxTenths = sample.tempTenths;
        }
    }

    private static void appendSample(Session session, Sample sample) {
        if (session.samples.size() >= MAX_SAMPLES) {
            // Halve the older points, keep the newest sample, and continue.
            List<Sample> thinned = new ArrayList<>(session.samples.size() / 2 + 2);
            for (int i = 0; i < session.samples.size(); i += 2) {
                thinned.add(session.samples.get(i));
            }
            Sample newest = session.samples.get(session.samples.size() - 1);
            if (thinned.get(thinned.size() - 1) != newest) {
                thinned.add(newest);
            }
            session.samples.clear();
            session.samples.addAll(thinned);
        }
        session.samples.add(sample);
        updateTempMax(session, sample);
    }

    private static JSONObject toJson(Session session) {
        try {
            JSONObject object = new JSONObject();
            object.put("st", session.start);
            object.put("en", session.end);
            object.put("sp", session.startPct);
            object.put("ep", session.endPct);
            object.put("tm", session.tempMaxTenths);
            JSONArray samples = new JSONArray();
            for (Sample sample : session.samples) {
                JSONArray row = new JSONArray();
                row.put(sample.t);
                row.put(sample.pct);
                row.put(sample.tempTenths);
                row.put(sample.currentMa);
                row.put(sample.voltageMv);
                samples.put(row);
            }
            object.put("sa", samples);
            return object;
        } catch (JSONException e) {
            return null;
        }
    }

    private static Session fromJson(JSONObject object) {
        if (object == null) {
            return null;
        }
        try {
            Session session = new Session();
            session.start = object.optLong("st", 0L);
            session.end = object.optLong("en", 0L);
            session.startPct = object.optInt("sp", 0);
            session.endPct = object.optInt("ep", session.startPct);
            session.tempMaxTenths = object.optInt("tm", UNKNOWN_TEMP);
            JSONArray samples = object.optJSONArray("sa");
            if (samples != null) {
                for (int i = 0; i < samples.length(); i++) {
                    JSONArray row = samples.optJSONArray(i);
                    if (row == null || row.length() < 5) {
                        continue;
                    }
                    Sample sample = new Sample(
                            row.optLong(0, session.start),
                            row.optInt(1, session.startPct),
                            row.optInt(2, UNKNOWN_TEMP),
                            row.optInt(3, 0),
                            row.optInt(4, 0));
                    session.samples.add(sample);
                    updateTempMax(session, sample);
                }
            }
            if (session.start == 0L && !session.samples.isEmpty()) {
                session.start = session.samples.get(0).t;
            }
            return session;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Session readActive(SharedPreferences preferences) {
        String raw = preferences.getString(KEY_ACTIVE, null);
        if (raw == null) {
            return null;
        }
        try {
            return fromJson(new JSONObject(raw));
        } catch (JSONException e) {
            return null;
        }
    }

    private static List<Session> readFinished(SharedPreferences preferences) {
        List<Session> result = new ArrayList<>();
        String raw = preferences.getString(KEY_FINISHED, null);
        if (raw == null) {
            return result;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length() && result.size() < MAX_FINISHED; i++) {
                JSONObject object = array.optJSONObject(i);
                Session session = fromJson(object);
                if (session != null && session.end > 0L) {
                    result.add(session);
                }
            }
        } catch (JSONException ignored) {
            // Corrupt history is treated as empty rather than crashing the app.
        }
        return result;
    }

    private static void writeActive(SharedPreferences preferences, Session session) {
        JSONObject object = toJson(session);
        if (object != null) {
            preferences.edit().putString(KEY_ACTIVE, object.toString()).apply();
        }
    }

    private static void writeFinished(SharedPreferences preferences, List<Session> sessions) {
        JSONArray array = new JSONArray();
        for (Session session : sessions) {
            JSONObject object = toJson(session);
            if (object != null) {
                array.put(object);
            }
        }
        preferences.edit().putString(KEY_FINISHED, array.toString()).apply();
    }

    private static void pushFinished(SharedPreferences preferences, Session session) {
        List<Session> finished = readFinished(preferences);
        finished.add(0, session);
        while (finished.size() > MAX_FINISHED) {
            finished.remove(finished.size() - 1);
        }
        writeFinished(preferences, finished);
        preferences.edit().remove(KEY_ACTIVE).apply();
    }

    private static Session ensureActiveInternal(SharedPreferences preferences, BatterySnapshot snapshot) {
        Session session = new Session();
        session.start = snapshot.timestamp;
        session.startPct = snapshot.percent;
        session.endPct = snapshot.percent;
        appendSample(session, sampleOf(snapshot));
        writeActive(preferences, session);
        return session;
    }

    public static synchronized Session getActive(Context context) {
        return readActive(prefs(context));
    }

    public static synchronized boolean hasActive(Context context) {
        return prefs(context).getString(KEY_ACTIVE, null) != null;
    }

    public static synchronized List<Session> getFinished(Context context) {
        return readFinished(prefs(context));
    }

    public static synchronized Session getDisplaySession(Context context) {
        SharedPreferences preferences = prefs(context);
        Session active = readActive(preferences);
        if (active != null) {
            return active;
        }
        List<Session> finished = readFinished(preferences);
        return finished.isEmpty() ? null : finished.get(0);
    }

    /** Starts a session when needed and returns the active session. */
    public static synchronized Session ensureActive(Context context, BatterySnapshot snapshot) {
        SharedPreferences preferences = prefs(context);
        Session active = readActive(preferences);
        if (active != null) {
            return active;
        }
        return ensureActiveInternal(preferences, snapshot);
    }

    /**
     * Adds a sample at most once per minute, or sooner when the percentage or
     * temperature changes. The JSON is only rewritten when a sample is added.
     */
    public static synchronized Session recordTick(Context context, BatterySnapshot snapshot) {
        SharedPreferences preferences = prefs(context);
        Session active = readActive(preferences);
        if (active == null) {
            return ensureActiveInternal(preferences, snapshot);
        }
        if (active.samples.isEmpty()) {
            appendSample(active, sampleOf(snapshot));
            writeActive(preferences, active);
            return active;
        }
        Sample last = active.samples.get(active.samples.size() - 1);
        long now = snapshot.timestamp;
        if (now < last.t) {
            return active;
        }
        long interval = active.samples.size() >= 240 ? LATE_SAMPLE_INTERVAL_MS : BASE_SAMPLE_INTERVAL_MS;
        int tempTenths = Float.isNaN(snapshot.tempC) ? UNKNOWN_TEMP : Math.round(snapshot.tempC * 10f);
        boolean tempChanged = tempTenths != UNKNOWN_TEMP && last.tempTenths != UNKNOWN_TEMP
                && Math.abs(tempTenths - last.tempTenths) >= 10;
        boolean shouldAdd = snapshot.percent != last.pct
                || tempChanged
                || now - last.t >= interval;
        if (shouldAdd) {
            appendSample(active, sampleOf(snapshot));
            active.endPct = snapshot.percent;
            writeActive(preferences, active);
        }
        return active;
    }

    /** Ends the active session with the given snapshot. */
    public static synchronized Session finalizeActive(Context context, BatterySnapshot snapshot) {
        SharedPreferences preferences = prefs(context);
        Session active = readActive(preferences);
        if (active == null) {
            return null;
        }
        Sample last = active.samples.isEmpty() ? null : active.samples.get(active.samples.size() - 1);
        if (snapshot != null) {
            boolean canAppend = last == null
                    || (snapshot.timestamp >= last.t
                    && (snapshot.timestamp - last.t >= 1000L || snapshot.percent != last.pct));
            if (canAppend) {
                appendSample(active, sampleOf(snapshot));
                last = active.samples.get(active.samples.size() - 1);
            }
            active.end = last == null ? snapshot.timestamp : Math.max(snapshot.timestamp, last.t);
            active.endPct = snapshot.percent;
        } else {
            active.end = active.samples.isEmpty() ? active.start : active.samples.get(active.samples.size() - 1).t;
            active.endPct = active.samples.isEmpty() ? active.startPct : active.samples.get(active.samples.size() - 1).pct;
        }
        active.endPct = Math.max(0, Math.min(100, active.endPct));
        pushFinished(preferences, active);
        return active;
    }

    /** Ends a session whose disconnect was missed, using the last known sample. */
    public static synchronized Session finalizeStale(Context context) {
        SharedPreferences preferences = prefs(context);
        Session active = readActive(preferences);
        if (active == null) {
            return null;
        }
        if (!active.samples.isEmpty()) {
            Sample last = active.samples.get(active.samples.size() - 1);
            active.end = last.t;
            active.endPct = last.pct;
        } else {
            active.end = Math.max(active.start + 1000L, active.start);
            active.endPct = active.startPct;
        }
        pushFinished(preferences, active);
        return active;
    }

    /** Closes a leftover active session if the phone is no longer plugged in. */
    public static synchronized void reconcile(Context context, BatterySnapshot snapshot) {
        if (snapshot != null && !snapshot.isPlugged() && hasActive(context)) {
            finalizeStale(context);
        }
    }

    public static synchronized void clearAll(Context context) {
        prefs(context).edit().remove(KEY_ACTIVE).remove(KEY_FINISHED).apply();
    }

    /** Removes saved history while leaving an ongoing charging session untouched. */
    public static synchronized void clearFinished(Context context) {
        prefs(context).edit().remove(KEY_FINISHED).apply();
    }
}
