package com.deliciousdiamond.greencharge;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Pure charging mode: a distraction-free black screen with a green bolt.
 * While it is visible it wins over the normal power-saving rules and applies
 * every available action at its strongest setting. Double-tap (or Back) exits;
 * full charge, unplugging and task removal also end it and restore settings.
 */
public class PureChargingActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean resumed;
    private boolean exiting;
    private GestureDetector gestureDetector;
    private TextView noteView;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!resumed || exiting) {
                return;
            }
            handleBattery(BatterySnapshot.read(PureChargingActivity.this));
            if (!exiting) {
                handler.postDelayed(this, 1000L);
            }
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                handleBattery(BatterySnapshot.fromIntent(PureChargingActivity.this, intent));
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_pure_charging);

        noteView = findViewById(R.id.pure_note);
        setupGlow();
        setupGestureDetector();
        playEntranceAnimation();
        applyImmersiveMode();

        BatterySnapshot snapshot = BatterySnapshot.read(this);
        if (snapshot.isPlugged() && !snapshot.isFull()) {
            OptimizeManager.setPureModeActive(this, true);
            OptimizeManager.sync(this, snapshot);
            MonitorService.start(this);
        }
        updateNote();
    }

    private void setupGlow() {
        View glowView = findViewById(R.id.pure_glow);
        int green = getColor(R.color.pure_green);
        GradientDrawable glow = new GradientDrawable();
        glow.setShape(GradientDrawable.OVAL);
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setColors(new int[]{
                Ui.withAlpha(green, 128), Ui.withAlpha(green, 40), Color.TRANSPARENT
        });
        glow.setGradientCenter(0.5f, 0.5f);
        glow.setGradientRadius(Ui.dp(this, 100f));
        glowView.setBackground(glow);
    }

    private void setupGestureDetector() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent event) {
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent event) {
                exitPureMode(0);
                return true;
            }
        });
        gestureDetector.setIsLongpressEnabled(false);
    }

    private void playEntranceAnimation() {
        View iconWrap = findViewById(R.id.pure_icon_wrap);
        View glow = findViewById(R.id.pure_glow);
        View title = findViewById(R.id.pure_title);
        View subtitle = findViewById(R.id.pure_subtitle);
        View footer = findViewById(R.id.pure_footer);
        DecelerateInterpolator easeOut = new DecelerateInterpolator(1.8f);

        iconWrap.setAlpha(0f);
        iconWrap.setScaleX(0.72f);
        iconWrap.setScaleY(0.72f);
        glow.setAlpha(0f);
        title.setAlpha(0f);
        title.setTranslationY(Ui.dp(this, 18f));
        subtitle.setAlpha(0f);
        subtitle.setTranslationY(Ui.dp(this, 14f));
        footer.setAlpha(0f);

        iconWrap.animate()
                .alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(520L)
                .setInterpolator(easeOut)
                .start();
        glow.animate()
                .alpha(1f)
                .setStartDelay(100L)
                .setDuration(650L)
                .start();
        title.animate()
                .alpha(1f).translationY(0f)
                .setStartDelay(160L)
                .setDuration(420L)
                .setInterpolator(easeOut)
                .start();
        subtitle.animate()
                .alpha(1f).translationY(0f)
                .setStartDelay(250L)
                .setDuration(420L)
                .setInterpolator(easeOut)
                .start();
        footer.animate()
                .alpha(1f)
                .setStartDelay(430L)
                .setDuration(320L)
                .start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        applyImmersiveMode();
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000L);
        updateNote();
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(tick);
        try {
            unregisterReceiver(batteryReceiver);
        } catch (IllegalArgumentException ignored) {
            // Not registered yet.
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
    }

    private void applyImmersiveMode() {
        Window window = getWindow();
        window.setStatusBarColor(Color.BLACK);
        window.setNavigationBarColor(Color.BLACK);
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(event);
        }
        return super.dispatchTouchEvent(event);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        // Back is a secondary exit in addition to the documented double-tap.
        exitPureMode(0);
    }

    private void handleBattery(BatterySnapshot snapshot) {
        if (exiting) {
            return;
        }
        if (!snapshot.isPlugged()) {
            exitPureMode(R.string.pure_unplug_toast);
            return;
        }
        if (snapshot.isFull()) {
            exitPureMode(R.string.pure_full_toast);
            return;
        }
        if (!OptimizeManager.isPureModeActive(this)) {
            // The service can end pure mode first; leave the screen quietly.
            exitPureMode(0);
            return;
        }
        updateNote();
    }

    private void updateNote() {
        if (noteView == null) {
            return;
        }
        if (!OptimizeManager.canWriteSettings(this)) {
            noteView.setText(R.string.pure_note_write);
            noteView.setVisibility(View.VISIBLE);
        } else if (!OptimizeManager.hasDndAccess(this)) {
            noteView.setText(R.string.pure_note_dnd);
            noteView.setVisibility(View.VISIBLE);
        } else {
            noteView.setVisibility(View.GONE);
        }
    }

    private void exitPureMode(int toastRes) {
        if (exiting) {
            return;
        }
        exiting = true;
        handler.removeCallbacks(tick);
        OptimizeManager.setPureModeActive(this, false);
        OptimizeManager.sync(this, BatterySnapshot.read(this));
        if (toastRes != 0) {
            Toast.makeText(this, toastRes, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.pure_under_enter, R.anim.pure_exit);
    }
}
