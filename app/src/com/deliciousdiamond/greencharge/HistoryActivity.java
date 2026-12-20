package com.deliciousdiamond.greencharge;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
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
import android.view.animation.DecelerateInterpolator;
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
    private ValueAnimator themeAnimator;
    private int themeToken = 0;

    private View rootView;
    private BlurredAuraView auraView;
    private ImageView btnBack;
    private ImageView ivEmptyIcon;
    private TextView btnClear;
    private TextView tvHistoryTitle;
    private TextView tvHistorySub;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;
    private View emptyState;
    private View emptyIconBadge;
    private LinearLayout sessionList;
    private final List<CardRefs> cards = new ArrayList<>();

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
                animateThemeTo(mode);
                loadSessions();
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

        rootView = findViewById(R.id.history_root);
        auraView = findViewById(R.id.history_aura);
        btnBack = findViewById(R.id.btn_back);
        btnClear = findViewById(R.id.btn_clear);
        tvHistoryTitle = findViewById(R.id.tv_history_title);
        tvHistorySub = findViewById(R.id.tv_history_sub);
        emptyState = findViewById(R.id.empty_state);
        emptyIconBadge = findViewById(R.id.empty_icon_badge);
        ivEmptyIcon = findViewById(R.id.iv_empty_icon);
        tvEmptyTitle = findViewById(R.id.tv_empty_title);
        tvEmptyDesc = findViewById(R.id.tv_empty_desc);
        sessionList = findViewById(R.id.session_list);

        btnBack.setOnClickListener(view -> finish());
        btnClear.setOnClickListener(view -> confirmClear());
        applyCurrentTheme();
        applySystemBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppTheme.Mode detected = AppTheme.detect(this);
        if (detected != currentMode) {
            currentMode = detected;
            animateThemeTo(detected);
        }
        registerReceiver(modeReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        applyCurrentTheme();
        loadSessions();
    }

    @Override
    protected void onPause() {
        try {
            unregisterReceiver(modeReceiver);
        } catch (IllegalArgumentException ignored) {
            // Not registered yet.
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        themeToken++;
        if (themeAnimator != null) {
            themeAnimator.cancel();
            themeAnimator = null;
        }
        super.onDestroy();
    }

    private void applyCurrentTheme() {
        final AppTheme.Palette p = palette;
        if (p == null || rootView == null) {
            return;
        }
        rootView.setBackgroundColor(p.background);
        auraView.setPalette(p);
        Ui.styleIconButton(btnBack, 40f, Color.TRANSPARENT, p.ripple);
        btnBack.setImageTintList(ColorStateList.valueOf(p.onSurface));
        Ui.styleButton(btnClear, Color.TRANSPARENT, Color.TRANSPARENT,
                p.primary, 20f, p.ripple);
        emptyIconBadge.setBackground(Ui.oval(p.primaryContainer));
        ivEmptyIcon.setImageTintList(ColorStateList.valueOf(p.primary));
        tvHistoryTitle.setTextColor(p.onSurface);
        tvHistorySub.setTextColor(p.onSurfaceVariant);
        tvEmptyTitle.setTextColor(p.onSurface);
        tvEmptyDesc.setTextColor(p.onSurfaceVariant);
        for (CardRefs ref : cards) {
            styleCard(ref, p);
        }
        applySystemBarColors();
    }

    private void animateThemeTo(AppTheme.Mode mode) {
        final AppTheme.Palette from = palette;
        final AppTheme.Palette to = AppTheme.palette(this, mode);
        themeToken++;
        final int token = themeToken;
        if (themeAnimator != null) {
            themeAnimator.cancel();
        }
        if (from == null) {
            palette = to;
            applyCurrentTheme();
            return;
        }
        themeAnimator = ValueAnimator.ofFloat(0f, 1f);
        themeAnimator.setDuration(520L);
        themeAnimator.setInterpolator(new DecelerateInterpolator());
        themeAnimator.addUpdateListener(animation -> {
            if (token != themeToken) {
                return;
            }
            palette = AppTheme.interpolate(from, to, (float) animation.getAnimatedValue());
            applyCurrentTheme();
        });
        themeAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (token != themeToken) {
                    return;
                }
                themeAnimator = null;
                palette = to;
                applyCurrentTheme();
            }
        });
        themeAnimator.start();
    }

    private void applySystemBars() {
        applySystemBarColors();
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    private void applySystemBarColors() {
        Window window = getWindow();
        window.setStatusBarColor(palette.background);
        window.setNavigationBarColor(palette.surfaceContainer);
    }

    private void styleCard(CardRefs ref, AppTheme.Palette p) {
        Ui.setCard(ref.card, this, p.surface, p.outlineVariant, 24f);
        ref.date.setTextColor(p.onSurface);
        ref.level.setTextColor(p.onSurface);
        ref.meta.setTextColor(p.onSurfaceVariant);
        ref.badge.setBackground(Ui.rounded(this, 12f,
                ref.ongoing ? p.primary : p.primaryContainer));
        ref.badge.setTextColor(ref.ongoing ? p.onPrimary : p.onPrimaryContainer);
        ref.chart.setPalette(p);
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
        cards.clear();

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

            CardRefs ref = new CardRefs();
            ref.card = card;
            ref.date = card.findViewById(R.id.tv_session_date);
            ref.badge = card.findViewById(R.id.tv_session_badge);
            ref.level = card.findViewById(R.id.tv_session_level);
            ref.meta = card.findViewById(R.id.tv_session_meta);
            ref.chart = card.findViewById(R.id.session_chart);
            ref.ongoing = session.isOngoing();

            ref.date.setText(sessionTitle(session));
            ref.badge.setText(ref.ongoing ? R.string.session_ongoing : R.string.session_done);
            int endPercent = ref.ongoing ? session.lastPercent() : session.endPct;
            ref.level.setText(getString(R.string.session_level_range, session.startPct, endPercent));

            String duration = Formats.duration(this, session.durationMillis());
            float peakTemp = session.tempMaxC();
            String peakText = Float.isNaN(peakTemp)
                    ? getString(R.string.session_no_temp)
                    : getString(R.string.session_peak_temp, Formats.temp(peakTemp));
            float avgPower = session.averagePowerW();
            String powerText = Float.isNaN(avgPower)
                    ? getString(R.string.session_no_power)
                    : getString(R.string.session_avg_power, Formats.power(avgPower));
            ref.meta.setText(duration + " · " + peakText + " · " + powerText);
            ref.chart.setSession(session);
            styleCard(ref, palette);

            cards.add(ref);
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

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        finish();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.page_enter_left, R.anim.page_exit_right);
    }

    private static final class CardRefs {
        View card;
        TextView date;
        TextView badge;
        TextView level;
        TextView meta;
        SparklineView chart;
        boolean ongoing;
    }
}
