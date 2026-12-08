package app.hourlychime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

import java.util.Calendar;

/** Fires on the hour: plays the chime (if still wanted) and arms the next one. */
public class ChimeReceiver extends BroadcastReceiver {
    // Skip a chime that arrives very late (e.g. phone was off), instead of chiming at :17
    private static final long MAX_LATE_MS = 5 * 60 * 1000;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        Context app = ctx.getApplicationContext();
        Prefs p = new Prefs(app);
        long due = intent.getLongExtra(Scheduler.EXTRA_TIME, 0);
        long now = System.currentTimeMillis();

        // Always line up the following chime first
        Scheduler.reschedule(app);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(due);
        boolean shouldPlay = p.enabled()
                && due > 0
                && Math.abs(now - due) < MAX_LATE_MS
                && Scheduler.isChimeTime(p, c);
        if (!shouldPlay) return;

        PendingResult result = goAsync();
        PowerManager pm = app.getSystemService(PowerManager.class);
        PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HourlyChime:play");
        wl.acquire(10_000);
        ChimePlayer.play(p.sound(), p.volume(), p.playWhenSilent(), () -> {
            if (wl.isHeld()) wl.release();
            result.finish();
        });
    }
}
