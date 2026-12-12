package app.flipcover;

import android.app.Activity;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** Big clock, date and battery shown through the closed cover, on top of the lock screen. */
public class ClockActivity extends Activity {
    static volatile boolean showing;
    private static ClockActivity current;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable timeUp = this::goDark;

    static void dismiss() {
        ClockActivity a = current;
        if (a != null) a.finish();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        Prefs prefs = new Prefs(this);

        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = prefs.clockBrightness() / 100f;
        getWindow().setAttributes(lp);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);

        TextClock time = new TextClock(this);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextSize(96);
        time.setTextColor(Color.WHITE);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        time.setGravity(Gravity.CENTER);
        root.addView(time);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, MMMM d");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextSize(22);
        date.setTextColor(Color.WHITE);
        date.setGravity(Gravity.CENTER);
        root.addView(date);

        TextView batt = new TextView(this);
        batt.setTextSize(18);
        batt.setTextColor(0xFFB0BEC5);
        batt.setGravity(Gravity.CENTER);
        batt.setPadding(0, dp(18), 0, 0);
        batt.setText(batteryText());
        root.addView(batt);

        // Tapping the cover turns it straight off again.
        root.setOnClickListener(v -> goDark());
        setContentView(root);

        current = this;
        showing = true;
        h.postDelayed(timeUp, prefs.clockSeconds() * 1000L);
    }

    private String batteryText() {
        Intent s = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (s == null) return "";
        int lvl = s.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = s.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int st = s.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = st == BatteryManager.BATTERY_STATUS_CHARGING
                || st == BatteryManager.BATTERY_STATUS_FULL;
        if (lvl < 0) return "";
        return Math.round(lvl * 100f / scale) + "%" + (charging ? "  ⚡ charging" : "");
    }

    /** Time's up: turn the screen off (cover still closed). */
    private void goDark() {
        CoverService s = CoverService.instance;
        if (s != null && CoverService.coverClosed) s.lockNow();
        finish();
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacks(timeUp);
        if (current == this) { current = null; showing = false; }
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
