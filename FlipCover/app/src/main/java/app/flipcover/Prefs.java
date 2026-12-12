package app.flipcover;

import android.content.Context;
import android.content.SharedPreferences;

/** All settings, in one place. */
final class Prefs {
    static final String FILE = "flipcover";
    private final SharedPreferences p;

    Prefs(Context c) { p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    SharedPreferences raw() { return p; }

    boolean lockOnClose() { return p.getBoolean("lockOnClose", true); }
    void setLockOnClose(boolean v) { p.edit().putBoolean("lockOnClose", v).apply(); }

    boolean wakeOnOpen() { return p.getBoolean("wakeOnOpen", true); }
    void setWakeOnOpen(boolean v) { p.edit().putBoolean("wakeOnOpen", v).apply(); }

    boolean showClock() { return p.getBoolean("showClock", true); }
    void setShowClock(boolean v) { p.edit().putBoolean("showClock", v).apply(); }

    /** Seconds the clock stays lit through the cover. */
    int clockSeconds() { return p.getInt("clockSeconds", 10); }
    void setClockSeconds(int v) { p.edit().putInt("clockSeconds", v).apply(); }

    /** 10..100 percent. */
    int clockBrightness() { return p.getInt("clockBrightness", 70); }
    void setClockBrightness(int v) { p.edit().putInt("clockBrightness", v).apply(); }

    /** How long the sensor must stay covered before it counts as "closed". */
    int closeDelayMs() { return p.getInt("closeDelayMs", 600); }
    void setCloseDelayMs(int v) { p.edit().putInt("closeDelayMs", v).apply(); }

    /** If false, opening only wakes the screen when the cover itself turned it off. */
    boolean wakeAlways() { return p.getBoolean("wakeAlways", true); }
    void setWakeAlways(boolean v) { p.edit().putBoolean("wakeAlways", v).apply(); }
}
