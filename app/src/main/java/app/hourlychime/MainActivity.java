package app.hourlychime;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.ToggleButton;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Single settings screen, built in code to keep the app tiny. */
public class MainActivity extends Activity {
    private static final int ACCENT = 0xFF3F6FD8;
    private static final String[] DAY_LETTERS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    private Prefs prefs;
    private TextView nextText;
    private Button exactBtn;
    private final ToggleButton[] dayButtons = new ToggleButton[7];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Hourly Chime");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        nextText = new TextView(this);
        nextText.setTextSize(15);
        nextText.setPadding(0, dp(4), 0, dp(16));
        root.addView(nextText);

        // Master switch
        Switch onSwitch = new Switch(this);
        onSwitch.setText("Chime every hour");
        onSwitch.setTextSize(18);
        onSwitch.setChecked(prefs.enabled());
        onSwitch.setOnCheckedChangeListener((v, on) -> { prefs.setEnabled(on); changed(); });
        root.addView(onSwitch, matchWrap());

        // Hours
        root.addView(header("Hours"));
        LinearLayout hours = new LinearLayout(this);
        hours.setGravity(Gravity.CENTER_VERTICAL);
        hours.addView(label("From"));
        hours.addView(hourSpinner(prefs.startHour(), h -> prefs.setStartHour(h)));
        hours.addView(label("  to"));
        hours.addView(hourSpinner(prefs.endHour(), h -> prefs.setEndHour(h)));
        root.addView(hours);
        root.addView(hint("Chimes on the hour from the first time through the last, including both."));

        // Days
        root.addView(header("Days"));
        LinearLayout days = new LinearLayout(this);
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            ToggleButton t = new ToggleButton(this);
            t.setTextOn(DAY_LETTERS[i]);
            t.setTextOff(DAY_LETTERS[i]);
            t.setAllCaps(false);
            t.setTextSize(13);
            t.setMinWidth(0);
            t.setMinimumWidth(0);
            t.setPadding(0, 0, 0, 0);
            t.setChecked(prefs.dayOn(i));
            styleDay(t);
            t.setOnCheckedChangeListener((v, on) -> {
                int d = prefs.days();
                d = on ? (d | (1 << idx)) : (d & ~(1 << idx));
                prefs.setDays(d);
                styleDay(t);
                changed();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            days.addView(t, lp);
            dayButtons[i] = t;
        }
        root.addView(days);
        LinearLayout presets = new LinearLayout(this);
        presets.addView(smallButton("Weekdays", v -> setDays(Prefs.WEEKDAYS)));
        presets.addView(smallButton("Every day", v -> setDays(0b1111111)));
        root.addView(presets);

        // Sound
        root.addView(header("Sound"));
        Spinner sound = new Spinner(this);
        ArrayAdapter<String> sa = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, Prefs.SOUND_NAMES);
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sound.setAdapter(sa);
        sound.setSelection(prefs.sound());
        sound.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                prefs.setSound(pos);
                if (!first) preview();
                first = false;
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        root.addView(sound, matchWrap());

        root.addView(label("Volume"));
        SeekBar vol = new SeekBar(this);
        vol.setMax(100);
        vol.setProgress(prefs.volume());
        vol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { prefs.setVolume(v); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { preview(); }
        });
        root.addView(vol, matchWrap());

        CheckBox silent = new CheckBox(this);
        silent.setText("Chime even when the phone is on silent");
        silent.setChecked(prefs.playWhenSilent());
        silent.setOnCheckedChangeListener((v, on) -> prefs.setPlayWhenSilent(on));
        root.addView(silent);
        root.addView(hint("Off: follows your notification volume and silent mode. "
                + "On: uses the alarm volume instead."));

        Button test = new Button(this);
        test.setText("Play test chime");
        LinearLayout.LayoutParams tl = matchWrap();
        tl.topMargin = dp(12);
        root.addView(test, tl);
        test.setOnClickListener(v -> preview());

        // Permission / reliability help
        exactBtn = new Button(this);
        exactBtn.setText("Allow exact timing (recommended)");
        exactBtn.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        root.addView(exactBtn, matchWrap());

        root.addView(header("If chimes stop"));
        root.addView(hint("Some phones (Samsung, Xiaomi, OnePlus and others) pause apps to save battery. "
                + "If chimes go missing, set Hourly Chime's battery usage to \"Unrestricted\"."));
        Button battery = new Button(this);
        battery.setText("Open battery settings for this app");
        battery.setOnClickListener(v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()))));
        root.addView(battery, matchWrap());

        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        changed();
    }

    private void setDays(int mask) {
        // Toggle listeners write each change; set the mask last so it wins
        for (int i = 0; i < 7; i++) dayButtons[i].setChecked((mask & (1 << i)) != 0);
        prefs.setDays(mask);
        changed();
    }

    private void preview() {
        ChimePlayer.play(prefs.sound(), prefs.volume(), prefs.playWhenSilent(), null);
    }

    /** Re-arm the alarm and refresh the status line. */
    private void changed() {
        long next = Scheduler.reschedule(this);
        if (!prefs.enabled()) {
            nextText.setText("Chimes are off");
        } else if (next < 0) {
            nextText.setText("No days selected");
        } else {
            String pattern = DateFormat.is24HourFormat(this) ? "EEEE HH:mm" : "EEEE h:mm a";
            nextText.setText("Next chime: " +
                    new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(next)));
        }
        exactBtn.setVisibility(Scheduler.canExact(this) ? View.GONE : View.VISIBLE);
    }

    // ---- small UI helpers ----

    interface IntSink { void put(int v); }

    private Spinner hourSpinner(int selected, IntSink sink) {
        boolean h24 = DateFormat.is24HourFormat(this);
        String[] labels = new String[24];
        Calendar c = Calendar.getInstance();
        SimpleDateFormat f = new SimpleDateFormat(h24 ? "HH:00" : "h a", Locale.getDefault());
        for (int h = 0; h < 24; h++) {
            c.set(Calendar.HOUR_OF_DAY, h);
            c.set(Calendar.MINUTE, 0);
            labels[h] = f.format(c.getTime());
        }
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(selected);
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                sink.put(pos);
                changed();
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        return s;
    }

    private void styleDay(ToggleButton t) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(22));
        if (t.isChecked()) {
            g.setColor(ACCENT);
            t.setTextColor(Color.WHITE);
        } else {
            g.setColor(Color.TRANSPARENT);
            g.setStroke(dp(1), 0xFF9AA3B5);
            t.setTextColor(0xFF555E70);
        }
        t.setBackground(g);
    }

    private TextView header(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setAllCaps(true);
        t.setLetterSpacing(0.08f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setPadding(0, dp(24), 0, dp(8));
        return t;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setPadding(0, dp(8), dp(4), dp(4));
        return t;
    }

    private TextView hint(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setAlpha(0.7f);
        t.setPadding(0, dp(2), 0, dp(4));
        return t;
    }

    private Button smallButton(String s, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(ACCENT);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
