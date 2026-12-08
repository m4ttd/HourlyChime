package app.hourlychime;

import android.content.Context;
import android.content.SharedPreferences;

/** All user settings, stored in SharedPreferences. */
final class Prefs {
    static final String[] SOUND_NAMES = {"Soft chime", "Two-tone", "Bell", "Short beep", "Rising notes"};

    // Day bits: index 0 = Monday ... 6 = Sunday
    static final int WEEKDAYS = 0b0011111;

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    boolean enabled()        { return sp.getBoolean("enabled", false); }
    int startHour()          { return sp.getInt("start", 9); }
    int endHour()            { return sp.getInt("end", 17); }
    int days()               { return sp.getInt("days", WEEKDAYS); }
    int sound()              { return sp.getInt("sound", 0); }
    int volume()             { return sp.getInt("volume", 60); }
    boolean playWhenSilent() { return sp.getBoolean("silent", false); }

    void setEnabled(boolean v)        { sp.edit().putBoolean("enabled", v).apply(); }
    void setStartHour(int v)          { sp.edit().putInt("start", v).apply(); }
    void setEndHour(int v)            { sp.edit().putInt("end", v).apply(); }
    void setDays(int v)               { sp.edit().putInt("days", v).apply(); }
    void setSound(int v)              { sp.edit().putInt("sound", v).apply(); }
    void setVolume(int v)             { sp.edit().putInt("volume", v).apply(); }
    void setPlayWhenSilent(boolean v) { sp.edit().putBoolean("silent", v).apply(); }

    boolean dayOn(int mondayIndex) { return (days() & (1 << mondayIndex)) != 0; }
}
