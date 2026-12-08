package app.hourlychime;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/** Works out the next chime time and arms a single alarm for it. */
final class Scheduler {
    static final String EXTRA_TIME = "chime_time";

    private Scheduler() {}

    /** Monday = 0 ... Sunday = 6 */
    static int mondayIndex(Calendar c) {
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    /** Whether a chime is due at this (top-of-the-hour) time under the current settings. */
    static boolean isChimeTime(Prefs p, Calendar c) {
        if (!p.dayOn(mondayIndex(c))) return false;
        int h = c.get(Calendar.HOUR_OF_DAY);
        int s = p.startHour(), e = p.endHour();
        // Allows ranges that cross midnight, e.g. 22 -> 2
        return s <= e ? (h >= s && h <= e) : (h >= s || h <= e);
    }

    /** Next chime after 'fromMillis', or -1 if nothing is scheduled. */
    static long nextChime(Prefs p, long fromMillis) {
        if (!p.enabled() || p.days() == 0) return -1;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(fromMillis);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 24 * 8; i++) {
            c.add(Calendar.HOUR_OF_DAY, 1);
            if (isChimeTime(p, c)) return c.getTimeInMillis();
        }
        return -1;
    }

    private static PendingIntent pending(Context ctx, long when) {
        Intent i = new Intent(ctx, ChimeReceiver.class).putExtra(EXTRA_TIME, when);
        return PendingIntent.getBroadcast(ctx, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean canExact(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
    }

    /** Cancels any pending alarm and arms the next one. Returns the scheduled time or -1. */
    static long reschedule(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        am.cancel(pending(ctx, 0));
        long next = nextChime(new Prefs(ctx), System.currentTimeMillis());
        if (next < 0) return -1;
        PendingIntent pi = pending(ctx, next);
        if (canExact(ctx)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi);
        } else {
            // Fallback: may drift by a few minutes, but still chimes.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi);
        }
        return next;
    }
}
