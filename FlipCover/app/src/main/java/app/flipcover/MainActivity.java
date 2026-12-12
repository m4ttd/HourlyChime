package app.flipcover;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Single settings screen, built in code to keep the app tiny. */
public class MainActivity extends Activity {
    private static final int ACCENT = 0xFF3F6FD8;
    private static final int[] CLOCK_SECONDS = {5, 10, 15, 20, 30, 60};
    private static final int[] CLOSE_DELAYS = {300, 600, 1000, 1500, 2000};

    private Prefs prefs;
    private TextView statusText, coverText, logText;
    private Button enableBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Flip Cover");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        statusText = new TextView(this);
        statusText.setTextSize(15);
        statusText.setPadding(0, dp(4), 0, dp(8));
        root.addView(statusText);

        enableBtn = button("Turn on Flip Cover in Accessibility settings", v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(enableBtn, matchWrap());
        root.addView(note("If Android says the setting is restricted: open App info for Flip Cover "
                + "(button below), tap ⋮ in the top corner, choose \"Allow restricted settings\", then try again."));
        root.addView(button("App info", v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))), matchWrap());

        // Live sensor check
        root.addView(header("Test"));
        coverText = new TextView(this);
        coverText.setTextSize(20);
        coverText.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(coverText);
        root.addView(note("While this screen is open the phone won't lock. Close the cover: one buzz = "
                + "CLOSED detected, two buzzes = open again. On the S10 the sensor is under the screen "
                + "near the top, just left of centre."));
        logText = new TextView(this);
        logText.setTextSize(12);
        logText.setTypeface(Typeface.MONOSPACE);
        root.addView(logText);

        // Behaviour
        root.addView(header("When the cover closes"));
        root.addView(toggle("Lock the phone", prefs.lockOnClose(), prefs::setLockOnClose), matchWrap());
        root.addView(toggle("Show a clock through the cover", prefs.showClock(), prefs::setShowClock), matchWrap());
        root.addView(picker("Clock stays on for", CLOCK_SECONDS, prefs.clockSeconds(), " s", prefs::setClockSeconds));
        root.addView(label("Clock brightness"));
        SeekBar bright = new SeekBar(this);
        bright.setMax(90);
        bright.setProgress(prefs.clockBrightness() - 10);
        bright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { if (u) prefs.setClockBrightness(p + 10); }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        root.addView(bright, matchWrap());
        root.addView(button("Preview clock", v -> startActivity(new Intent(this, ClockActivity.class))), matchWrap());
        root.addView(note("Press the power button with the cover closed to see the clock again. "
                + "Tap the cover to turn it off early."));

        root.addView(header("When the cover opens"));
        root.addView(toggle("Turn the screen on", prefs.wakeOnOpen(), prefs::setWakeOnOpen), matchWrap());
        root.addView(toggle("Even if the screen was already off when it closed", prefs.wakeAlways(),
                prefs::setWakeAlways), matchWrap());
        root.addView(note("Turn the second switch off if the screen lights up when you take the phone out of a pocket."));

        root.addView(header("Fine tuning"));
        root.addView(picker("Covered for at least", CLOSE_DELAYS, prefs.closeDelayMs(), " ms", prefs::setCloseDelayMs));
        root.addView(note("Raise this if the phone locks when your hand passes over the top of the screen. "
                + "Nothing happens during phone calls."));
        root.addView(button("Battery: don't restrict this app", v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))), matchWrap());

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        CoverService.testMode = true;
        CoverService.stateListener = this::refresh;
        refresh();
    }

    @Override
    protected void onPause() {
        CoverService.testMode = false;
        CoverService.stateListener = null;
        super.onPause();
    }

    private void refresh() {
        CoverService s = CoverService.instance;
        boolean on = s != null;
        if (!CoverService.hasSensor(this)) {
            statusText.setText("⚠ This phone has no proximity sensor that apps can use, so the cover can't be detected.");
        } else if (on) {
            statusText.setText("✔ Running." + (s.sensorWakesUp() ? "" :
                    " (This phone's sensor sleeps with the screen, so Flip Cover keeps it awake — uses a little more battery.)"));
        } else {
            statusText.setText("✖ Not running yet. Tap the button below, then Installed services (or Installed apps) → Flip Cover → On.");
        }
        enableBtn.setVisibility(on ? View.GONE : View.VISIBLE);
        if (!on) {
            coverText.setText("Cover: (turn on the accessibility service first)");
            logText.setText("");
            return;
        }
        coverText.setText("Cover: " + (CoverService.coverClosed ? "CLOSED"
                : CoverService.rawNear ? "covered…" : "open"));
        StringBuilder sb = new StringBuilder("Sensor: ").append(CoverService.sensorInfo)
                .append("\nRecent readings (newest first):");
        synchronized (CoverService.log) {
            if (CoverService.log.isEmpty()) sb.append("\n   none yet");
            for (String l : CoverService.log) sb.append("\n   ").append(l);
        }
        logText.setText(sb);
    }

    // ---- small UI helpers ---------------------------------------------------------------

    interface IntSetter { void set(int v); }
    interface BoolSetter { void set(boolean v); }

    private View picker(String text, int[] values, int current, String unit, IntSetter set) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(label(text));
        LinearLayout btns = new LinearLayout(this);
        Button[] all = new Button[values.length];
        for (int i = 0; i < values.length; i++) {
            final int v = values[i];
            Button bt = new Button(this);
            bt.setText(v + unit);
            bt.setAllCaps(false);
            bt.setTextSize(13);
            bt.setPadding(0, 0, 0, 0);
            all[i] = bt;
            bt.setOnClickListener(x -> { set.set(v); mark(all, values, v); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            btns.addView(bt, lp);
        }
        mark(all, values, current);
        row.addView(btns);
        return row;
    }

    private void mark(Button[] all, int[] values, int cur) {
        for (int i = 0; i < all.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(8));
            if (values[i] == cur) { g.setColor(ACCENT); all[i].setTextColor(0xFFFFFFFF); }
            else { g.setColor(0x223F6FD8); all[i].setTextColor(ACCENT); }
            all[i].setBackground(g);
        }
    }

    private Switch toggle(String text, boolean on, BoolSetter set) {
        Switch s = new Switch(this);
        s.setText(text);
        s.setTextSize(16);
        s.setChecked(on);
        s.setPadding(0, dp(8), 0, dp(8));
        s.setOnCheckedChangeListener((v, c) -> set.set(c));
        return s;
    }

    private Button button(String text, View.OnClickListener l) {
        Button bt = new Button(this);
        bt.setText(text);
        bt.setAllCaps(false);
        bt.setOnClickListener(l);
        return bt;
    }

    private TextView header(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(13);
        v.setTextColor(ACCENT);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, dp(22), 0, dp(4));
        return v;
    }

    private TextView label(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(16);
        v.setPadding(0, dp(8), 0, dp(4));
        return v;
    }

    private TextView note(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(13);
        v.setAlpha(0.7f);
        v.setPadding(0, dp(2), 0, dp(6));
        return v;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
