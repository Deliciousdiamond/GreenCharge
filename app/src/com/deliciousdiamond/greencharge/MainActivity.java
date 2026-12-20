package com.deliciousdiamond.greencharge;

import android.app.Activity;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Single-activity Material 3 interface with three pages:
 * charging dashboard, power-saving controls and settings.
 */
public class MainActivity extends Activity {
    private static final String STATE_TAB = "selected_tab";
    private static final String GITHUB_URL = "https://github.com/Deliciousdiamond/GreenCharge";
    private static final int TAB_HOME = 0;
    private static final int TAB_SAVE = 1;
    private static final int TAB_SETTINGS = 2;
    private static final long TICK_MS = 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private int currentTab = TAB_HOME;
    private AppTheme.Mode currentMode;
    private AppTheme.Palette palette;
    private BatterySnapshot currentSnapshot;
    private SessionStore.Session activeForUi;
    private int lastChartPercent = -1;
    private int tickCount;
    private boolean resumed;
    private boolean bindingUi;
    private String appVersion = "";
    private ValueAnimator themeAnimator;
    private int themeToken = 0;
    private int pageTransitionToken = 0;
    private final List<ThemedText> themedTexts = new ArrayList<>();
    private final List<ThemedIcon> themedIcons = new ArrayList<>();

    private View rootView;
    private BlurredAuraView auraView;
    private View pageHome;
    private View pageSave;
    private View pageSettings;

    // Chrome
    private TextView tvPageTitle;
    private LinearLayout bottomNav;
    private LinearLayout navHome;
    private LinearLayout navSave;
    private LinearLayout navSettings;
    private View navHomeIndicator;
    private View navSaveIndicator;
    private View navSettingsIndicator;
    private ImageView navHomeIcon;
    private ImageView navSaveIcon;
    private ImageView navSettingsIcon;
    private TextView navHomeLabel;
    private TextView navSaveLabel;
    private TextView navSettingsLabel;

    // Home
    private View cardHero;
    private View heroBadge;
    private View statPanel;
    private View cardChart;
    private View cardTip;
    private View cardDetails;
    private View detailsDivider;
    private View heroDivider1;
    private View heroDivider2;
    private TextView tvHeroStatus;
    private TextView tvHeroSub;
    private TextView tvPower;
    private TextView tvTemp;
    private TextView tvEstimate;
    private TextView btnPureMode;
    private TextView btnManageSave;
    private TextView btnOpenHistory;
    private TextView tvChartTitle;
    private TextView btnChartMore;
    private TextView tvChartCaption;
    private TextView tvTip;
    private BatteryGaugeView gauge;
    private SparklineView homeChart;
    private TextView tvVoltage;
    private TextView tvCurrent;
    private TextView tvHealth;
    private TextView tvTechnology;
    private TextView tvDuration;
    private TextView tvAdded;

    // Optimize
    private View cardOptMaster;
    private View cardPure;
    private View cardPermWrite;
    private View cardPermDnd;
    private View cardOptions;
    private View cardWhy;
    private View boxBrightness;
    private View boxTimeout;
    private View segTimeout;
    private View optDivider1;
    private View optDivider2;
    private View optDivider3;
    private View optDivider4;
    private Switch switchMaster;
    private Switch switchDim;
    private Switch switchTimeout;
    private Switch switchSync;
    private Switch switchQuiet;
    private Switch switchDnd;
    private TextView tvOptStatus;
    private TextView btnPureOptimize;
    private TextView btnGrantWrite;
    private TextView btnGrantDnd;
    private TextView tvBrightness;
    private TextView btnRestore;
    private TextView btnBatterySaver;
    private TextView seg5;
    private TextView seg15;
    private TextView seg30;
    private TextView seg60;
    private SeekBar seekBrightness;

    // Settings
    private View cardNotif;
    private View cardReminders;
    private View cardAbout;
    private View boxTargetSeg;
    private View segTarget;
    private View reminderDivider;
    private Switch switchTarget;
    private Switch switchTemp;
    private TextView btnNotifGo;
    private TextView segTarget80;
    private TextView segTarget90;
    private TextView segTarget100;
    private TextView tvVersion;
    private TextView btnGithub;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                BatterySnapshot snapshot = BatterySnapshot.fromIntent(MainActivity.this, intent);
                refreshUi(snapshot, snapshot.percent != lastChartPercent);
            }
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!resumed) {
                return;
            }
            tickCount++;
            refreshUi(BatterySnapshot.read(MainActivity.this), tickCount % 5 == 0);
            handler.postDelayed(this, TICK_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentSnapshot = BatterySnapshot.read(this);
        currentMode = AppTheme.modeFor(currentSnapshot);
        setTheme(AppTheme.themeRes(currentMode));
        palette = AppTheme.palette(this, currentMode);
        NotificationHelper.ensureChannels(this);
        setContentView(R.layout.activity_main);

        bindViews();
        collectThemedViews();
        setupChrome();
        setupHome();
        setupOptimize();
        setupSettings();

        currentTab = savedInstanceState == null ? TAB_HOME
                : savedInstanceState.getInt(STATE_TAB, TAB_HOME);
        applyCurrentTheme();
        selectTab(currentTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BatterySnapshot snapshot = BatterySnapshot.read(this);
        if (OptimizeManager.isPureModeActive(this)) {
            if (snapshot.isPlugged() && !snapshot.isFull()) {
                // The launcher may bring the main task forward after the pure
                // screen was recreated or removed from the top of the stack.
                MonitorService.start(this);
                launchPureModeActivity();
                return;
            }
            OptimizeManager.setPureModeActive(this, false);
        }
        resumed = true;
        OptimizeManager.sync(this, snapshot);
        if (snapshot.isPlugged()) {
            MonitorService.start(this);
        }
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        applySystemBars();
        refreshUi(snapshot, true);
        refreshOptimizeUi();
        refreshSettingsUi();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, TICK_MS);
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(ticker);
        try {
            unregisterReceiver(batteryReceiver);
        } catch (IllegalArgumentException ignored) {
            // Not registered yet.
        }
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTab);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && resumed) {
            refreshOptimizeUi();
            refreshSettingsUi();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        pageTransitionToken++;
        pageHome.animate().cancel();
        pageSave.animate().cancel();
        pageSettings.animate().cancel();
        tvPageTitle.animate().cancel();
        themeToken++;
        if (themeAnimator != null) {
            themeAnimator.cancel();
            themeAnimator = null;
        }
        super.onDestroy();
    }

    // ---------------------------------------------------------------------
    // Binding and static styling
    // ---------------------------------------------------------------------

    private void bindViews() {
        rootView = findViewById(R.id.activity_root);
        auraView = findViewById(R.id.aura);
        pageHome = findViewById(R.id.page_home);
        pageSave = findViewById(R.id.page_save);
        pageSettings = findViewById(R.id.page_settings);

        tvPageTitle = findViewById(R.id.tv_page_title);
        bottomNav = findViewById(R.id.bottom_nav);
        navHome = findViewById(R.id.nav_home);
        navSave = findViewById(R.id.nav_save);
        navSettings = findViewById(R.id.nav_settings);
        navHomeIndicator = navHome.findViewById(R.id.nav_indicator);
        navSaveIndicator = navSave.findViewById(R.id.nav_indicator);
        navSettingsIndicator = navSettings.findViewById(R.id.nav_indicator);
        navHomeIcon = navHome.findViewById(R.id.nav_icon);
        navSaveIcon = navSave.findViewById(R.id.nav_icon);
        navSettingsIcon = navSettings.findViewById(R.id.nav_icon);
        navHomeLabel = navHome.findViewById(R.id.nav_label);
        navSaveLabel = navSave.findViewById(R.id.nav_label);
        navSettingsLabel = navSettings.findViewById(R.id.nav_label);

        cardHero = findViewById(R.id.card_hero);
        heroBadge = findViewById(R.id.hero_badge);
        statPanel = findViewById(R.id.stat_panel);
        cardChart = findViewById(R.id.card_chart);
        cardTip = findViewById(R.id.card_tip);
        cardDetails = findViewById(R.id.card_details);
        detailsDivider = findViewById(R.id.details_divider);
        heroDivider1 = findViewById(R.id.hero_divider_1);
        heroDivider2 = findViewById(R.id.hero_divider_2);
        tvHeroStatus = findViewById(R.id.tv_hero_status);
        tvHeroSub = findViewById(R.id.tv_hero_sub);
        tvPower = findViewById(R.id.tv_power);
        tvTemp = findViewById(R.id.tv_temp);
        tvEstimate = findViewById(R.id.tv_estimate);
        btnPureMode = findViewById(R.id.btn_pure_mode);
        btnManageSave = findViewById(R.id.btn_manage_save);
        btnOpenHistory = findViewById(R.id.btn_open_history);
        tvChartTitle = findViewById(R.id.tv_chart_title);
        btnChartMore = findViewById(R.id.btn_chart_more);
        tvChartCaption = findViewById(R.id.tv_chart_caption);
        tvTip = findViewById(R.id.tv_tip);
        gauge = findViewById(R.id.gauge);
        homeChart = findViewById(R.id.home_chart);
        tvVoltage = findViewById(R.id.tv_voltage);
        tvCurrent = findViewById(R.id.tv_current);
        tvHealth = findViewById(R.id.tv_health);
        tvTechnology = findViewById(R.id.tv_technology);
        tvDuration = findViewById(R.id.tv_duration);
        tvAdded = findViewById(R.id.tv_added);

        cardOptMaster = findViewById(R.id.card_opt_master);
        cardPure = findViewById(R.id.card_pure);
        cardPermWrite = findViewById(R.id.card_perm_write);
        cardPermDnd = findViewById(R.id.card_perm_dnd);
        cardOptions = findViewById(R.id.card_options);
        cardWhy = findViewById(R.id.card_why);
        boxBrightness = findViewById(R.id.box_brightness);
        boxTimeout = findViewById(R.id.box_timeout);
        segTimeout = findViewById(R.id.seg_timeout);
        optDivider1 = findViewById(R.id.opt_divider_1);
        optDivider2 = findViewById(R.id.opt_divider_2);
        optDivider3 = findViewById(R.id.opt_divider_3);
        optDivider4 = findViewById(R.id.opt_divider_4);
        switchMaster = findViewById(R.id.switch_master);
        switchDim = findViewById(R.id.switch_dim);
        switchTimeout = findViewById(R.id.switch_timeout);
        switchSync = findViewById(R.id.switch_sync);
        switchQuiet = findViewById(R.id.switch_quiet);
        switchDnd = findViewById(R.id.switch_dnd);
        tvOptStatus = findViewById(R.id.tv_opt_status);
        btnPureOptimize = findViewById(R.id.btn_pure_optimize);
        btnGrantWrite = findViewById(R.id.btn_grant_write);
        btnGrantDnd = findViewById(R.id.btn_grant_dnd);
        tvBrightness = findViewById(R.id.tv_brightness);
        btnRestore = findViewById(R.id.btn_restore);
        btnBatterySaver = findViewById(R.id.btn_battery_saver);
        seg5 = findViewById(R.id.seg_5);
        seg15 = findViewById(R.id.seg_15);
        seg30 = findViewById(R.id.seg_30);
        seg60 = findViewById(R.id.seg_60);
        seekBrightness = findViewById(R.id.seek_brightness);

        cardNotif = findViewById(R.id.card_notif);
        cardReminders = findViewById(R.id.card_reminders);
        cardAbout = findViewById(R.id.card_about);
        boxTargetSeg = findViewById(R.id.box_target_seg);
        segTarget = findViewById(R.id.seg_target);
        reminderDivider = findViewById(R.id.reminder_divider);
        switchTarget = findViewById(R.id.switch_target);
        switchTemp = findViewById(R.id.switch_temp);
        btnNotifGo = findViewById(R.id.btn_notif_go);
        segTarget80 = findViewById(R.id.seg_target_80);
        segTarget90 = findViewById(R.id.seg_target_90);
        segTarget100 = findViewById(R.id.seg_target_100);
        tvVersion = findViewById(R.id.tv_version);
        btnGithub = findViewById(R.id.btn_github);
    }

    /**
     * Records which palette role each XML-themed TextView/ImageView currently
     * uses, so a runtime palette change can recolor existing views in place.
     * View colours that are set by code during each apply pass are skipped here.
     */
    private void collectThemedViews() {
        themedTexts.clear();
        themedIcons.clear();
        collectThemedViews(rootView);
    }

    private void collectThemedViews(View view) {
        if (view instanceof TextView) {
            TextView textView = (TextView) view;
            int role = AppTheme.findRole(palette, textView.getCurrentTextColor());
            if (role >= 0) {
                themedTexts.add(new ThemedText(textView, role));
            }
        } else if (view instanceof ImageView) {
            ImageView imageView = (ImageView) view;
            ColorStateList tint = imageView.getImageTintList();
            if (tint != null) {
                int role = AppTheme.findRole(palette, tint.getDefaultColor());
                if (role >= 0) {
                    themedIcons.add(new ThemedIcon(imageView, role));
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectThemedViews(group.getChildAt(i));
            }
        }
    }

    private void setupChrome() {
        bottomNav.setBackground(Ui.roundedTop(this, 28f, palette.surfaceContainer));
        navHomeLabel.setText(R.string.tab_dashboard);
        navSaveLabel.setText(R.string.tab_save);
        navSettingsLabel.setText(R.string.tab_settings);
        navSaveIcon.setImageResource(R.drawable.ic_eco);
        navSettingsIcon.setImageResource(R.drawable.ic_settings);

        navHome.setBackground(Ui.transparentRipple(palette.ripple));
        navSave.setBackground(Ui.transparentRipple(palette.ripple));
        navSettings.setBackground(Ui.transparentRipple(palette.ripple));
        navHome.setOnClickListener(view -> selectTab(TAB_HOME));
        navSave.setOnClickListener(view -> selectTab(TAB_SAVE));
        navSettings.setOnClickListener(view -> selectTab(TAB_SETTINGS));
    }

    private void setupHome() {
        Ui.setCard(cardHero, this, palette.primaryContainer, Color.TRANSPARENT, 28f);
        heroBadge.setBackground(Ui.oval(palette.surface));
        Ui.setCard(statPanel, this, palette.surface, Color.TRANSPARENT, 20f);
        heroDivider1.setBackgroundColor(palette.outlineVariant);
        heroDivider2.setBackgroundColor(palette.outlineVariant);
        Ui.setCard(cardChart, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardTip, this, palette.surfaceContainer, Color.TRANSPARENT, 24f);

        Ui.styleButton(btnPureMode, palette.primary, Color.TRANSPARENT,
                palette.onPrimary, 26f, Ui.withAlpha(palette.onPrimary, 0x33));
        Ui.styleButton(btnManageSave, Color.TRANSPARENT, palette.outline,
                palette.primary, 24f, palette.ripple);
        Ui.styleButton(btnOpenHistory, Color.TRANSPARENT, palette.outline,
                palette.primary, 24f, palette.ripple);
        Ui.styleButton(btnChartMore, Color.TRANSPARENT, Color.TRANSPARENT,
                palette.primary, 20f, palette.ripple);

        btnPureMode.setOnClickListener(view -> enterPureChargingMode());
        btnManageSave.setOnClickListener(view -> {
            if (!OptimizeManager.isMasterEnabled(this)) {
                OptimizeManager.setMasterEnabled(this, true);
                OptimizeManager.sync(this, latestSnapshot());
                toastPermissionHintIfNeeded();
            }
            selectTab(TAB_SAVE);
        });
        btnOpenHistory.setOnClickListener(view -> openHistory());
        btnChartMore.setOnClickListener(view -> openHistory());
    }

    private void setupOptimize() {
        Ui.setCard(cardOptMaster, this, palette.primaryContainer, Color.TRANSPARENT, 28f);
        Ui.setCard(cardPure, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardPermWrite, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardPermDnd, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardOptions, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardWhy, this, palette.surfaceContainer, Color.TRANSPARENT, 24f);
        Ui.setCard(segTimeout, this, palette.surfaceContainerHigh, Color.TRANSPARENT, 22f);
        optDivider1.setBackgroundColor(palette.outlineVariant);
        optDivider2.setBackgroundColor(palette.outlineVariant);
        optDivider3.setBackgroundColor(palette.outlineVariant);
        optDivider4.setBackgroundColor(palette.outlineVariant);

        Ui.tintSwitch(switchMaster, palette);
        Ui.tintSwitch(switchDim, palette);
        Ui.tintSwitch(switchTimeout, palette);
        Ui.tintSwitch(switchSync, palette);
        Ui.tintSwitch(switchQuiet, palette);
        Ui.tintSwitch(switchDnd, palette);
        Ui.tintSeekBar(seekBrightness, palette);

        styleTextButton(btnGrantWrite);
        styleTextButton(btnGrantDnd);
        styleTextButton(btnPureOptimize);
        styleTextButton(btnRestore);
        styleTextButton(btnBatterySaver);

        switchMaster.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                onMasterChanged(checked);
            }
        });
        switchDim.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                onDimChanged(checked);
            }
        });
        switchTimeout.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                onTimeoutChanged(checked);
            }
        });
        switchSync.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                onSyncChanged(checked);
            }
        });
        switchQuiet.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                onQuietChanged(checked);
            }
        });
        switchDnd.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                onDndChanged(checked);
            }
        });
        seekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !bindingUi) {
                    tvBrightness.setText(getString(R.string.opt_dim_level,
                            progress + OptimizeManager.MIN_BRIGHTNESS));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (bindingUi) {
                    return;
                }
                OptimizeManager.setBrightness(MainActivity.this,
                        seekBar.getProgress() + OptimizeManager.MIN_BRIGHTNESS);
                OptimizeManager.sync(MainActivity.this, latestSnapshot());
                refreshOptimizeUi();
            }
        });
        seg5.setOnClickListener(view -> selectTimeout(5));
        seg15.setOnClickListener(view -> selectTimeout(15));
        seg30.setOnClickListener(view -> selectTimeout(30));
        seg60.setOnClickListener(view -> selectTimeout(60));
        btnGrantWrite.setOnClickListener(view -> {
            if (!OptimizeManager.openWriteSettings(this)) {
                toast(R.string.settings_open_failed);
            }
        });
        btnGrantDnd.setOnClickListener(view -> {
            if (!OptimizeManager.openDndAccess(this)) {
                toast(R.string.settings_open_failed);
            }
        });
        btnRestore.setOnClickListener(view -> {
            OptimizeManager.setMasterEnabled(this, false);
            OptimizeManager.sync(this, latestSnapshot());
            refreshOptimizeUi();
            if (OptimizeManager.hasActiveChanges(this)) {
                toastPermissionHintIfNeeded();
            } else {
                toast(R.string.opt_toast_restored);
            }
        });
        btnBatterySaver.setOnClickListener(view -> {
            if (!OptimizeManager.openBatterySaver(this)) {
                toast(R.string.settings_open_failed);
            }
        });
        btnPureOptimize.setOnClickListener(view -> enterPureChargingMode());
    }

    private void setupSettings() {
        Ui.setCard(cardNotif, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardReminders, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(cardAbout, this, palette.surface, palette.outlineVariant, 24f);
        Ui.setCard(segTarget, this, palette.surfaceContainerHigh, Color.TRANSPARENT, 22f);
        reminderDivider.setBackgroundColor(palette.outlineVariant);

        Ui.tintSwitch(switchTarget, palette);
        Ui.tintSwitch(switchTemp, palette);
        styleTextButton(btnNotifGo);
        styleTextButton(btnGithub);

        switchTarget.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                ReminderPrefs.setTargetEnabled(this, checked);
                refreshSettingsUi();
            }
        });
        switchTemp.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingUi) {
                ReminderPrefs.setTempEnabled(this, checked);
                refreshSettingsUi();
            }
        });
        segTarget80.setOnClickListener(view -> selectTarget(80));
        segTarget90.setOnClickListener(view -> selectTarget(90));
        segTarget100.setOnClickListener(view -> selectTarget(100));
        btnNotifGo.setOnClickListener(view -> {
            if (!OptimizeManager.openNotificationSettings(this)) {
                toast(R.string.settings_open_failed);
            }
        });
        btnGithub.setOnClickListener(view -> openGithub());
        appVersion = loadVersionName();
        tvVersion.setText(getString(R.string.set_version, appVersion));
    }

    // ---------------------------------------------------------------------
    // Live Material 3 theming (no Activity recreation when the mode changes)
    // ---------------------------------------------------------------------

    /** Paints every themed view with the current (possibly interpolated) palette. */
    private void applyCurrentTheme() {
        final AppTheme.Palette p = palette;
        if (p == null || rootView == null) {
            return;
        }
        for (ThemedText themed : themedTexts) {
            themed.view.setTextColor(AppTheme.roleColor(p, themed.role));
        }
        for (ThemedIcon themed : themedIcons) {
            themed.view.setImageTintList(ColorStateList.valueOf(AppTheme.roleColor(p, themed.role)));
        }
        applyChromeTheme(p);
        applyHomeTheme(p);
        applyOptimizeTheme(p);
        applySettingsTheme(p);
        applySystemBarColors();
    }

    private void applyChromeTheme(AppTheme.Palette p) {
        rootView.setBackgroundColor(p.background);
        tvPageTitle.setTextColor(p.onSurface);
        auraView.setPalette(p);
        bottomNav.setBackground(Ui.roundedTop(this, 28f,
                Ui.withAlpha(p.surfaceContainer, 0xE6)));
        navHome.setBackground(Ui.transparentRipple(p.ripple));
        navSave.setBackground(Ui.transparentRipple(p.ripple));
        navSettings.setBackground(Ui.transparentRipple(p.ripple));
        styleNavItems();
    }

    private void applyHomeTheme(AppTheme.Palette p) {
        Ui.setCard(cardHero, this, p.primaryContainer, Color.TRANSPARENT, 28f);
        heroBadge.setBackground(Ui.oval(p.surface));
        Ui.setCard(statPanel, this, p.surface, Color.TRANSPARENT, 20f);
        heroDivider1.setBackgroundColor(p.outlineVariant);
        heroDivider2.setBackgroundColor(p.outlineVariant);
        Ui.setCard(cardDetails, this, p.surface, p.outlineVariant, 24f);
        detailsDivider.setBackgroundColor(p.outlineVariant);
        Ui.setCard(cardChart, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardTip, this, p.surfaceContainer, Color.TRANSPARENT, 24f);

        Ui.styleButton(btnPureMode, p.primary, Color.TRANSPARENT,
                p.onPrimary, 26f, Ui.withAlpha(p.onPrimary, 0x33));
        Ui.styleButton(btnManageSave, Color.TRANSPARENT, p.outline,
                p.primary, 24f, p.ripple);
        Ui.styleButton(btnOpenHistory, Color.TRANSPARENT, p.outline,
                p.primary, 24f, p.ripple);
        Ui.styleButton(btnChartMore, Color.TRANSPARENT, Color.TRANSPARENT,
                p.primary, 20f, p.ripple);
        gauge.setPalette(p);
        homeChart.setPalette(p);
    }

    private void applyOptimizeTheme(AppTheme.Palette p) {
        Ui.setCard(cardOptMaster, this, p.primaryContainer, Color.TRANSPARENT, 28f);
        Ui.setCard(cardPure, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardPermWrite, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardPermDnd, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardOptions, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardWhy, this, p.surfaceContainer, Color.TRANSPARENT, 24f);
        Ui.setCard(segTimeout, this, p.surfaceContainerHigh, Color.TRANSPARENT, 22f);
        optDivider1.setBackgroundColor(p.outlineVariant);
        optDivider2.setBackgroundColor(p.outlineVariant);
        optDivider3.setBackgroundColor(p.outlineVariant);
        optDivider4.setBackgroundColor(p.outlineVariant);

        Ui.tintSwitch(switchMaster, p);
        Ui.tintSwitch(switchDim, p);
        Ui.tintSwitch(switchTimeout, p);
        Ui.tintSwitch(switchSync, p);
        Ui.tintSwitch(switchQuiet, p);
        Ui.tintSwitch(switchDnd, p);
        Ui.tintSeekBar(seekBrightness, p);
        styleTextButton(btnGrantWrite);
        styleTextButton(btnGrantDnd);
        styleTextButton(btnPureOptimize);
        styleTextButton(btnRestore);
        styleTextButton(btnBatterySaver);
        tvOptStatus.setTextColor(p.onPrimaryContainer);
        styleSegments(new TextView[]{seg5, seg15, seg30, seg60},
                new int[]{5, 15, 30, 60}, OptimizeManager.getTimeoutSeconds(this));
    }

    private void applySettingsTheme(AppTheme.Palette p) {
        Ui.setCard(cardNotif, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardReminders, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(cardAbout, this, p.surface, p.outlineVariant, 24f);
        Ui.setCard(segTarget, this, p.surfaceContainerHigh, Color.TRANSPARENT, 22f);
        reminderDivider.setBackgroundColor(p.outlineVariant);
        Ui.tintSwitch(switchTarget, p);
        Ui.tintSwitch(switchTemp, p);
        styleTextButton(btnNotifGo);
        styleTextButton(btnGithub);
        styleSegments(new TextView[]{segTarget80, segTarget90, segTarget100},
                new int[]{80, 90, 100}, ReminderPrefs.getTargetPercent(this));
    }

    /** Animates palette roles over half a second instead of recreating the Activity. */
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

    private void styleTextButton(TextView view) {
        Ui.styleButton(view, Color.TRANSPARENT, Color.TRANSPARENT,
                palette.primary, 20f, palette.ripple);
    }

    private void applySystemBars() {
        applySystemBarColors();
        int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void applySystemBarColors() {
        Window window = getWindow();
        window.setStatusBarColor(palette.background);
        window.setNavigationBarColor(palette.surfaceContainer);
    }

    // ---------------------------------------------------------------------
    // Live battery UI
    // ---------------------------------------------------------------------

    private void refreshUi(BatterySnapshot snapshot, boolean refreshChart) {
        if (snapshot == null) {
            return;
        }
        currentSnapshot = snapshot;
        AppTheme.Mode mode = AppTheme.modeFor(snapshot);
        if (mode != currentMode) {
            currentMode = mode;
            animateThemeTo(mode);
        }
        if (refreshChart) {
            refreshChart(snapshot);
        }
        updateHome(snapshot);
    }

    private void refreshChart(BatterySnapshot snapshot) {
        if (!snapshot.isPlugged()) {
            SessionStore.reconcile(this, snapshot);
        }
        activeForUi = snapshot.isPlugged() ? SessionStore.getActive(this) : null;
        boolean usingActive = activeForUi != null;
        SessionStore.Session display = usingActive
                ? activeForUi : SessionStore.getDisplaySession(this);
        homeChart.setSession(display);
        lastChartPercent = snapshot.percent;
        tvChartTitle.setText(usingActive ? R.string.chart_title_active : R.string.chart_title_last);
        if (display == null) {
            tvChartCaption.setText(R.string.chart_caption_empty);
        } else if (usingActive) {
            tvChartCaption.setText(getString(R.string.chart_caption_active,
                    display.samples.size(), display.startPct));
        } else {
            int endPercent = display.end > 0L ? display.endPct : display.lastPercent();
            tvChartCaption.setText(getString(R.string.chart_caption_last,
                    display.samples.size(), display.startPct, endPercent));
        }
    }

    private void updateHome(BatterySnapshot snapshot) {
        boolean plugged = snapshot.isPlugged();
        boolean full = plugged && snapshot.isFull();
        boolean low = !plugged && snapshot.percent <= AppTheme.LOW_BATTERY_THRESHOLD;
        boolean activelyCharging = plugged && !full
                && snapshot.status == android.os.BatteryManager.BATTERY_STATUS_CHARGING;

        int statusRes;
        int gaugeRes;
        if (full) {
            statusRes = R.string.status_full;
            gaugeRes = R.string.gauge_full;
        } else if (plugged) {
            if (snapshot.isChargingNow()) {
                statusRes = R.string.status_charging;
                gaugeRes = R.string.gauge_charging;
            } else {
                statusRes = R.string.status_plugged;
                gaugeRes = R.string.gauge_plugged;
            }
        } else if (low) {
            statusRes = R.string.status_low;
            gaugeRes = R.string.gauge_low;
        } else {
            statusRes = R.string.status_idle;
            gaugeRes = R.string.gauge_idle;
        }

        tvHeroStatus.setText(statusRes);
        gauge.setData(snapshot.percent, activelyCharging, low, getString(gaugeRes));
        String plug = getString(snapshot.plugLabelRes());
        String health = getString(snapshot.healthLabelRes());
        tvHeroSub.setText(plugged
                ? getString(R.string.hero_sub_charging, plug, health)
                : getString(R.string.hero_sub_idle, snapshot.percent, health));

        tvVoltage.setText(Formats.voltage(snapshot.voltageV));
        tvCurrent.setText(plugged ? Formats.current(snapshot.currentMa)
                : getString(R.string.value_unavailable));
        tvHealth.setText(health);
        String technology = snapshot.technology;
        tvTechnology.setText(technology == null || technology.trim().isEmpty()
                ? getString(R.string.value_unavailable) : technology);
        if (plugged && activeForUi != null) {
            tvDuration.setText(Formats.durationCompact(this,
                    Math.max(0L, snapshot.timestamp - activeForUi.start)));
            int added = snapshot.percent - activeForUi.startPct;
            if (added > 0) {
                tvAdded.setText(getString(R.string.detail_added_value, added));
            } else {
                tvAdded.setText(R.string.detail_added_zero);
            }
        } else {
            tvDuration.setText(R.string.value_unavailable);
            tvAdded.setText(R.string.value_unavailable);
        }

        if (plugged && !full && !Float.isNaN(snapshot.powerW) && snapshot.powerW > 0f) {
            tvPower.setText(Formats.power(snapshot.powerW));
        } else {
            tvPower.setText(R.string.value_unavailable);
        }
        tvTemp.setText(Formats.temp(snapshot.tempC));

        int minutes = snapshot.estimateMinutesToFull(activeForUi);
        if (minutes == 0) {
            tvEstimate.setText(R.string.value_full);
        } else if (minutes > 0) {
            tvEstimate.setText(Formats.estimateShort(this, minutes));
        } else if (snapshot.isChargingNow() && activeForUi != null
                && snapshot.timestamp - activeForUi.start < 10 * 60_000L) {
            tvEstimate.setText(R.string.value_estimating);
        } else {
            tvEstimate.setText(R.string.value_unavailable);
        }

        tvTip.setText(tipFor(snapshot, plugged, full, low));
        btnManageSave.setText(OptimizeManager.isMasterEnabled(this)
                ? R.string.action_manage_save : R.string.action_start_save);
    }

    private int tipFor(BatterySnapshot snapshot, boolean plugged, boolean full, boolean low) {
        if (snapshot.health == android.os.BatteryManager.BATTERY_HEALTH_OVERHEAT) {
            return R.string.tip_overheat;
        }
        if (snapshot.health != android.os.BatteryManager.BATTERY_HEALTH_GOOD
                && snapshot.health != android.os.BatteryManager.BATTERY_HEALTH_UNKNOWN) {
            return R.string.tip_health;
        }
        if (!Float.isNaN(snapshot.tempC) && snapshot.tempC >= ReminderPrefs.TEMP_ALERT_C) {
            return R.string.tip_temperature;
        }
        if (full) {
            return R.string.tip_full;
        }
        if (plugged) {
            return R.string.tip_charging;
        }
        if (low) {
            return R.string.tip_low;
        }
        return R.string.tip_idle;
    }

    // ---------------------------------------------------------------------
    // Power-saving page
    // ---------------------------------------------------------------------

    private BatterySnapshot latestSnapshot() {
        return currentSnapshot != null ? currentSnapshot : BatterySnapshot.read(this);
    }

    private void onMasterChanged(boolean enabled) {
        OptimizeManager.setMasterEnabled(this, enabled);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
        if (enabled) {
            toastPermissionHintIfNeeded();
        } else if (OptimizeManager.hasActiveChanges(this)) {
            toastPermissionHintIfNeeded();
        } else {
            toast(R.string.opt_toast_off);
        }
    }

    private void onDimChanged(boolean enabled) {
        OptimizeManager.setDimEnabled(this, enabled);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
        if (enabled && OptimizeManager.isMasterEnabled(this)
                && !OptimizeManager.canWriteSettings(this)) {
            toast(R.string.opt_toast_need_write);
        }
    }

    private void onTimeoutChanged(boolean enabled) {
        OptimizeManager.setTimeoutEnabled(this, enabled);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
        if (enabled && OptimizeManager.isMasterEnabled(this)
                && !OptimizeManager.canWriteSettings(this)) {
            toast(R.string.opt_toast_need_write);
        }
    }

    private void onDndChanged(boolean enabled) {
        OptimizeManager.setDndEnabled(this, enabled);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
        if (enabled && OptimizeManager.isMasterEnabled(this)
                && !OptimizeManager.hasDndAccess(this)) {
            toast(R.string.opt_toast_need_dnd);
        }
    }

    private void onSyncChanged(boolean enabled) {
        OptimizeManager.setSyncEnabled(this, enabled);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
    }

    private void onQuietChanged(boolean enabled) {
        OptimizeManager.setQuietEnabled(this, enabled);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
        if (enabled && OptimizeManager.isMasterEnabled(this)
                && !OptimizeManager.canWriteSettings(this)) {
            toast(R.string.opt_toast_need_write);
        }
    }

    private void selectTimeout(int seconds) {
        OptimizeManager.setTimeoutSeconds(this, seconds);
        OptimizeManager.sync(this, latestSnapshot());
        refreshOptimizeUi();
    }

    private void toastPermissionHintIfNeeded() {
        boolean needsWrite = (OptimizeManager.isDimEnabled(this)
                || OptimizeManager.isTimeoutEnabled(this)
                || OptimizeManager.isQuietEnabled(this))
                && !OptimizeManager.canWriteSettings(this);
        if (needsWrite) {
            toast(R.string.opt_toast_need_write);
            return;
        }
        if (OptimizeManager.isDndEnabled(this) && !OptimizeManager.hasDndAccess(this)) {
            toast(R.string.opt_toast_need_dnd);
        }
    }

    private void refreshOptimizeUi() {
        boolean master = OptimizeManager.isMasterEnabled(this);
        boolean dim = OptimizeManager.isDimEnabled(this);
        boolean timeout = OptimizeManager.isTimeoutEnabled(this);
        boolean sync = OptimizeManager.isSyncEnabled(this);
        boolean quiet = OptimizeManager.isQuietEnabled(this);
        boolean dnd = OptimizeManager.isDndEnabled(this);
        int brightness = OptimizeManager.getBrightness(this);
        int seconds = OptimizeManager.getTimeoutSeconds(this);

        bindingUi = true;
        switchMaster.setChecked(master);
        switchDim.setChecked(dim);
        switchTimeout.setChecked(timeout);
        switchSync.setChecked(sync);
        switchQuiet.setChecked(quiet);
        switchDnd.setChecked(dnd);
        seekBrightness.setProgress(brightness - OptimizeManager.MIN_BRIGHTNESS);
        bindingUi = false;
        tvBrightness.setText(getString(R.string.opt_dim_level, brightness));

        Ui.setVisible(boxBrightness, dim);
        Ui.setVisible(boxTimeout, timeout);
        styleSegments(new TextView[]{seg5, seg15, seg30, seg60},
                new int[]{5, 15, 30, 60}, seconds);

        boolean canWrite = OptimizeManager.canWriteSettings(this);
        boolean canDnd = OptimizeManager.hasDndAccess(this);
        Ui.setVisible(cardPermWrite, master && (dim || timeout || quiet) && !canWrite);
        Ui.setVisible(cardPermDnd, master && dnd && !canDnd);

        String summary = OptimizeManager.getActiveSummary(this);
        boolean active = !summary.isEmpty();
        String status;
        if (!master) {
            status = getString(R.string.opt_status_off);
        } else if (active) {
            status = getString(R.string.opt_status_active, summary);
        } else if (((dim || timeout || quiet) && !canWrite) || (dnd && !canDnd)) {
            status = getString(R.string.opt_status_need_permission);
        } else if (!dim && !timeout && !sync && !quiet && !dnd) {
            status = getString(R.string.opt_status_none_selected);
        } else if (!latestSnapshot().isPlugged()) {
            status = getString(R.string.opt_status_waiting);
        } else {
            status = getString(R.string.opt_status_not_applied);
        }
        tvOptStatus.setText(status);
        tvOptStatus.setTextColor(palette.onPrimaryContainer);
        Ui.setVisible(btnRestore, active);
    }

    private void styleSegments(TextView[] views, int[] values, int selectedValue) {
        for (int i = 0; i < views.length; i++) {
            boolean selected = values[i] == selectedValue;
            if (selected) {
                Ui.styleButton(views[i], palette.primary, Color.TRANSPARENT,
                        palette.onPrimary, 18f, Ui.withAlpha(palette.onPrimary, 0x33));
            } else {
                Ui.styleButton(views[i], Color.TRANSPARENT, Color.TRANSPARENT,
                        palette.onSurfaceVariant, 18f, palette.ripple);
            }
            views[i].setSelected(selected);
        }
    }

    // ---------------------------------------------------------------------
    // Settings page
    // ---------------------------------------------------------------------

    private void selectTarget(int percent) {
        ReminderPrefs.setTargetPercent(this, percent);
        refreshSettingsUi();
    }

    private void refreshSettingsUi() {
        boolean targetEnabled = ReminderPrefs.isTargetEnabled(this);
        bindingUi = true;
        switchTarget.setChecked(targetEnabled);
        switchTemp.setChecked(ReminderPrefs.isTempEnabled(this));
        bindingUi = false;

        Ui.setVisible(boxTargetSeg, targetEnabled);
        styleSegments(new TextView[]{segTarget80, segTarget90, segTarget100},
                new int[]{80, 90, 100}, ReminderPrefs.getTargetPercent(this));
        Ui.setVisible(cardNotif, !NotificationHelper.notificationsEnabled(this));
    }

    private String loadVersionName() {
        try {
            String version = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            return version == null ? "" : version;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void openGithub() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)));
        } catch (ActivityNotFoundException | SecurityException e) {
            toast(R.string.settings_open_failed);
        }
    }

    // ---------------------------------------------------------------------
    // Navigation and small helpers
    // ---------------------------------------------------------------------

    private void selectTab(int tab) {
        if (tab != TAB_HOME && tab != TAB_SAVE && tab != TAB_SETTINGS) {
            tab = TAB_HOME;
        }
        final boolean animate = resumed && tab != currentTab;
        final int previousTab = currentTab;
        currentTab = tab;
        if (tab == TAB_SAVE) {
            refreshOptimizeUi();
        } else if (tab == TAB_SETTINGS) {
            refreshSettingsUi();
        }

        if (!animate) {
            finishPageTransition();
            setOnlyPageVisible(tab);
            updatePageTitle(false);
            styleNavItems();
            animateNavSelection(tab, false);
            return;
        }

        startPageTransition(previousTab, tab);
        updatePageTitle(true);
        styleNavItems();
        animateNavSelection(tab, true);
    }

    private View pageViewFor(int tab) {
        if (tab == TAB_SAVE) {
            return pageSave;
        }
        if (tab == TAB_SETTINGS) {
            return pageSettings;
        }
        return pageHome;
    }

    private void setOnlyPageVisible(int tab) {
        pageHome.setVisibility(tab == TAB_HOME ? View.VISIBLE : View.GONE);
        pageSave.setVisibility(tab == TAB_SAVE ? View.VISIBLE : View.GONE);
        pageSettings.setVisibility(tab == TAB_SETTINGS ? View.VISIBLE : View.GONE);
    }

    private void resetPageTransforms() {
        View[] pages = new View[]{pageHome, pageSave, pageSettings};
        for (View page : pages) {
            page.setAlpha(1f);
            page.setTranslationX(0f);
            page.setTranslationY(0f);
            page.setLayerType(View.LAYER_TYPE_NONE, null);
        }
    }

    private void cancelPageAnimations() {
        pageTransitionToken++;
        pageHome.animate().cancel();
        pageSave.animate().cancel();
        pageSettings.animate().cancel();
        resetPageTransforms();
    }

    private void cancelNavIndicatorAnimations() {
        View[] indicators = new View[]{navHomeIndicator, navSaveIndicator, navSettingsIndicator};
        for (View indicator : indicators) {
            indicator.animate().cancel();
            indicator.setScaleX(1f);
            indicator.setScaleY(1f);
            indicator.setAlpha(1f);
        }
    }

    /** Snaps all page animation state to the currently selected tab. */
    private void finishPageTransition() {
        cancelPageAnimations();
        tvPageTitle.animate().cancel();
        tvPageTitle.setAlpha(1f);
        tvPageTitle.setTranslationY(0f);
        cancelNavIndicatorAnimations();
    }

    /**
     * Fade-through transition: the old page fades/slides away, then the new
     * page fades and slides in from the navigation direction. No recreation,
     * so scroll positions and the live charging data stay intact.
     */
    private void startPageTransition(int fromTab, int toTab) {
        cancelPageAnimations();
        final int token = pageTransitionToken;
        final View out = pageViewFor(fromTab);
        final View in = pageViewFor(toTab);
        final float distance = Ui.dp(this, 26f);
        final int direction = toTab > fromTab ? 1 : -1;

        for (int tab = 0; tab < 3; tab++) {
            View page = pageViewFor(tab);
            if (page != out && page != in) {
                page.setVisibility(View.GONE);
            }
        }
        out.setVisibility(View.VISIBLE);
        out.setAlpha(1f);
        out.setTranslationX(0f);
        in.setVisibility(View.VISIBLE);
        in.setAlpha(0f);
        in.setTranslationX(direction * distance);

        out.animate()
                .alpha(0f)
                .translationX(-direction * distance * 0.55f)
                .setDuration(90L)
                .setInterpolator(new AccelerateInterpolator(1.5f))
                .withLayer()
                .withEndAction(() -> {
                    if (token != pageTransitionToken) {
                        return;
                    }
                    out.setVisibility(View.GONE);
                    out.setAlpha(1f);
                    out.setTranslationX(0f);
                    out.setLayerType(View.LAYER_TYPE_NONE, null);
                    in.animate()
                            .alpha(1f)
                            .translationX(0f)
                            .setDuration(250L)
                            .setInterpolator(new DecelerateInterpolator(1.8f))
                            .withLayer()
                            .withEndAction(() -> {
                                if (token != pageTransitionToken) {
                                    return;
                                }
                                in.setAlpha(1f);
                                in.setTranslationX(0f);
                                in.setLayerType(View.LAYER_TYPE_NONE, null);
                            })
                            .start();
                })
                .start();
    }

    private void updatePageTitle(boolean animate) {
        int titleRes;
        if (currentTab == TAB_SAVE) {
            titleRes = R.string.tab_save;
        } else if (currentTab == TAB_SETTINGS) {
            titleRes = R.string.tab_settings;
        } else {
            titleRes = R.string.tab_dashboard;
        }
        tvPageTitle.setText(titleRes);
        tvPageTitle.animate().cancel();
        if (!animate) {
            tvPageTitle.setAlpha(1f);
            tvPageTitle.setTranslationY(0f);
            return;
        }
        tvPageTitle.setAlpha(0f);
        tvPageTitle.setTranslationY(Ui.dp(this, 8f));
        tvPageTitle.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(240L)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    private void animateNavSelection(int tab, boolean animate) {
        cancelNavIndicatorAnimations();
        if (!animate) {
            return;
        }
        View selected = tab == TAB_SAVE ? navSaveIndicator
                : (tab == TAB_SETTINGS ? navSettingsIndicator : navHomeIndicator);
        selected.setScaleX(0.82f);
        selected.setScaleY(0.82f);
        selected.setAlpha(0.4f);
        selected.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(260L)
                .setInterpolator(new DecelerateInterpolator(1.8f))
                .start();
    }

    private void styleNavItems() {
        styleNavItem(navHome, navHomeIndicator, navHomeIcon, navHomeLabel,
                currentTab == TAB_HOME);
        styleNavItem(navSave, navSaveIndicator, navSaveIcon, navSaveLabel,
                currentTab == TAB_SAVE);
        styleNavItem(navSettings, navSettingsIndicator, navSettingsIcon, navSettingsLabel,
                currentTab == TAB_SETTINGS);
    }

    private void styleNavItem(View item, View indicator, ImageView icon, TextView label,
                              boolean selected) {
        indicator.setBackground(selected
                ? Ui.rounded(this, 16f, palette.secondaryContainer) : null);
        icon.setImageTintList(ColorStateList.valueOf(selected
                ? palette.onSecondaryContainer : palette.onSurfaceVariant));
        label.setTextColor(selected ? palette.onSurface : palette.onSurfaceVariant);
        item.setSelected(selected);
    }

    private void openHistory() {
        startActivity(new Intent(this, HistoryActivity.class));
        overridePendingTransition(R.anim.page_enter_right, R.anim.page_exit_left);
    }

    /**
     * Pure mode needs charging and the ability to adjust system settings;
     * everything else (including DND when permitted) is applied by its override.
     */
    private void enterPureChargingMode() {
        BatterySnapshot snapshot = BatterySnapshot.read(this);
        if (!snapshot.isPlugged()) {
            toast(R.string.pure_need_charger);
            return;
        }
        if (snapshot.isFull()) {
            toast(R.string.pure_already_full);
            return;
        }
        if (!OptimizeManager.canWriteSettings(this)) {
            toast(R.string.opt_toast_need_write);
            OptimizeManager.openWriteSettings(this);
            return;
        }
        OptimizeManager.setPureModeActive(this, true);
        OptimizeManager.sync(this, snapshot);
        MonitorService.start(this);
        launchPureModeActivity();
    }

    private void launchPureModeActivity() {
        startActivity(new Intent(this, PureChargingActivity.class));
        overridePendingTransition(R.anim.pure_enter, R.anim.pure_under_exit);
    }

    private void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }

    private static final class ThemedText {
        final TextView view;
        final int role;

        ThemedText(TextView view, int role) {
            this.view = view;
            this.role = role;
        }
    }

    private static final class ThemedIcon {
        final ImageView view;
        final int role;

        ThemedIcon(ImageView view, int role) {
            this.view = view;
            this.role = role;
        }
    }
}
