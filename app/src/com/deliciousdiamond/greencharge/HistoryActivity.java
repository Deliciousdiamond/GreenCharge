package com.deliciousdiamond.greencharge;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Lists the latest finished charging sessions plus the ongoing one, if any. */
public class HistoryActivity extends Activity {
    private AppTheme.Mode currentMode;
    private AppTheme.Palette palette;
    private boolean resumed;

    private ImageView btnBack;
    private TextView btnClear;
    private TextView tvHistorySub;
    private View emptyState;
    private View emptyIconBadge;
    private LinearLayout sessionList;
    private final SimpleDateFormat dateTimeFormat =
            new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA);
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm", Locale.CHINA);

    private final BroadcastReceiver modeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                return;
            }
            AppTheme.Mode mode = AppTheme.modeFor(BatterySnapshot.fromIntent(HistoryActivity.this, intent));
            if (mode != currentMode) {
                currentMode = mode;
                recreate();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentMode = AppTheme.detect(this);
        setTheme(AppTheme.themeRes(currentMode));
        palette = AppTheme.palette(this, currentMode);
        setContentView(R.layout.activity_history);

        btnBack = findViewById(R.id.btn_back);
        btnClear = findViewById(R.id.btn_clear);
        tvHistorySub = findViewById(R.id.tv_history_sub);
        emptyState = findViewById(R.id.empty_state);
        emptyIconBadge = findViewById(R.id.empty_icon_badge);
        sessionList = findViewById(R.id.session_list);

        Ui.styleIconButton(btnBack, 40f, Color.TRANSPARENT, palette.ripple);
        btnBack.setImageTintList(ColorStateList.valueOf(palette.onSurface));
        btnBack.setOnClickListener(view -> finish());
        Ui.styleButton(btnClear, Color.TRANSPARENT, Color.TRANSPARENT,
                palette.primary, 20f, palette.ripple);
        btnClear.setOnClickListener(view -> confirmClear());
        emptyIconBadge.setBackground(Ui.oval(palette.primaryContainer));
        applySystemBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (AppTheme.detect(this) != currentMode) {
            recreate();
            return;
        }
        resumed = true;
        registerReceiver(modeReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        applySystemBars();
        loadSessions();
    }

    @Override
    protected void onPause() {
        resumed = false;
        try {
            unregisterReceiver(modeReceiver);
        } catch (IllegalArgumentException ignored) {
            // Not registered after a recreate().
        }
        super.onPause();
    }

    private void applySystemBars() {
        Window window = getWindow();
        window.setStatusBarColor(palette.background);
        window.setNavigationBarColor(palette.surfaceContainer);
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    private void loadSessions() {
        BatterySnapshot snapshot = BatterySnapshot.read(this);
        if (!snapshot.isPlugged()) {
            SessionStore.reconcile(this, snapshot);
        }
        SessionStore.Session active = SessionStore.getActive(this);
        List<SessionStore.Session> finished = SessionStore.getFinished(this);
        List<SessionStore.Session> all = new ArrayList<>();
        if (active != null) {
            all.add(active);
        }
        all.addAll(finished);

        boolean hasAny = !all.isEmpty();
        Ui.setVisible(emptyState, !hasAny);
        Ui.setVisible(btnClear, !finished.isEmpty());
        tvHistorySub.setText(getString(R.string.history_count, all.size()));
        sessionList.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(this);
        for (SessionStore.Session session : all) {
            View card = inflater.inflate(R.layout.item_session, sessionList, false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = Math.round(Ui.dp(this, 14f));
            card.setLayoutParams(params);
            int pad = Math.round(Ui.dp(this, 18f));
            card.setPadding(pad, pad, pad, Math.round(Ui.dp(this, 14f)));
            Ui.setCard(card, this, palette.surface, palette.outlineVariant, 24f);

            TextView date = card.findViewById(R.id.tv_session_date);
            TextView badge = card.findViewById(R.id.tv_session_badge);
            TextView level = card.findViewById(R.id.tv_session_level);
            TextView meta = card.findViewById(R.id.tv_session_meta);
            SparklineView chart = card.findViewById(R.id.session_chart);

            date.setText(sessionTitle(session));
            boolean ongoing = session.isOngoing();
            badge.setText(ongoing ? R.string.session_ongoing : R.string.session_done);
            badge.setBackground(Ui.rounded(this, 12f, ongoing
                    ? palette.primary : palette.primaryContainer));
            badge.setTextColor(ongoing ? palette.onPrimary : palette.onPrimaryContainer);

            int endPercent = ongoing ? session.lastPercent() : session.endPct;
            level.setText(getString(R.string.session_level_range, session.startPct, endPercent));

            String duration = Formats.duration(this, session.durationMillis());
            float peakTemp = session.tempMaxC();
            String peakText = Float.isNaN(peakTemp)
                    ? getString(R.string.session_no_temp)
                    : getString(R.string.session_peak_temp, Formats.temp(peakTemp));
            float avgPower = session.averagePowerW();
            String powerText = Float.isNaN(avgPower)
                    ? getString(R.string.session_no_power)
                    : getString(R.string.session_avg_power, Formats.power(avgPower));
            meta.setText(duration + " · " + peakText + " · " + powerText);
            chart.setSession(session);

            sessionList.addView(card);
        }
    }

    private String sessionTitle(SessionStore.Session session) {
        long start = session.start;
        long end = session.effectiveEnd();
        String startText = dateTimeFormat.format(new Date(start));
        if (end <= start) {
            return startText;
        }
        Calendar first = Calendar.getInstance();
        first.setTimeInMillis(start);
        Calendar last = Calendar.getInstance();
        last.setTimeInMillis(end);
        boolean sameDay = first.get(Calendar.YEAR) == last.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == last.get(Calendar.DAY_OF_YEAR);
        return startText + " – " + (sameDay
                ? clockFormat.format(new Date(end))
                : dateTimeFormat.format(new Date(end)));
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.history_dialog_title)
                .setMessage(R.string.history_dialog_message)
                .setNegativeButton(R.string.history_dialog_cancel, null)
                .setPositiveButton(R.string.history_dialog_confirm, (dialog, which) -> {
                    SessionStore.clearFinished(this);
                    loadSessions();
                    Toast.makeText(this, R.string.history_cleared, Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
