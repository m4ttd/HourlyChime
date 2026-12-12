package app.flipcover;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/**
 * The brains. Runs as an accessibility service because that is the only way an ordinary
 * app can (a) lock the phone exactly like the power button and (b) be allowed to put the
 * clock on screen from the background.
 *
 * The cover is detected with the proximity sensor next to the earpiece: the cover's flap
 * sits right on top of it when closed.
 */
public class CoverService extends AccessibilityService implements SensorEventListener {

    /** Running instance, or null when the service is switched off. */
    static volatile CoverService instance;
    /** Last known cover state, for the settings screen. */
    static volatile boolean coverClosed;
    static volatile float lastReading = -1;
    static Runnable stateListener;

    private final Handler h = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private SensorManager sm;
    private Sensor prox;
    private PowerManager pm;
    private PowerManager.WakeLock cpuLock;
    private boolean nearRaw;
    private boolean coverTurnedScreenOff;
    private long clockLaunchedAt;

    private final Runnable closeConfirmed = () -> {
        if (!nearRaw || coverClosed) return;
        coverClosed = true;
        notifyUi();
        onCoverClosed();
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
                // Power button / notification lit the screen with the cover shut:
                // show the clock instead of the lock screen.
                if (coverClosed && prefs.showClock()
                        && !ClockActivity.showing
                        && SystemClock.elapsedRealtime() - clockLaunchedAt > 2000) {
                    showClock();
                }
            } else if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                if (!coverClosed) coverTurnedScreenOff = false;
            }
            updateCpuLock();
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        prefs = new Prefs(this);
        pm = (PowerManager) getSystemService(POWER_SERVICE);
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        // A "wake-up" proximity sensor keeps reporting while the screen is off.
        prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY, true);
        if (prox == null) prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        if (prox != null) sm.registerListener(this, prox, SensorManager.SENSOR_DELAY_NORMAL);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenReceiver, f);
        updateCpuLock();
        notifyUi();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        shutdown();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        shutdown();
        super.onDestroy();
    }

    private void shutdown() {
        if (instance != this) return;
        instance = null;
        h.removeCallbacksAndMessages(null);
        if (sm != null) sm.unregisterListener(this);
        try { unregisterReceiver(screenReceiver); } catch (RuntimeException ignored) { }
        if (cpuLock != null && cpuLock.isHeld()) cpuLock.release();
        coverClosed = false;
        notifyUi();
    }

    static boolean hasSensor(Context c) {
        SensorManager s = (SensorManager) c.getSystemService(SENSOR_SERVICE);
        return s.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null;
    }

    boolean sensorWakesUp() { return prox != null && prox.isWakeUpSensor(); }

    // ---- sensor -------------------------------------------------------------------------

    @Override
    public void onSensorChanged(SensorEvent e) {
        float v = e.values[0];
        lastReading = v;
        // Most sensors report either 0 (near) or their max range (far); a few report cm.
        boolean near = v < Math.min(e.sensor.getMaximumRange(), 3f) || v == 0f;
        if (near == nearRaw) { notifyUi(); return; }
        nearRaw = near;
        h.removeCallbacks(closeConfirmed);
        if (near) {
            h.postDelayed(closeConfirmed, prefs.closeDelayMs());
        } else if (coverClosed) {
            coverClosed = false;
            onCoverOpened();
        }
        notifyUi();
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    // ---- actions ------------------------------------------------------------------------

    private void onCoverClosed() {
        if (inCall()) return; // the sensor is covered by your ear, not the case
        if (pm.isInteractive()) {
            if (!prefs.lockOnClose()) return;
            coverTurnedScreenOff = true;
            lockNow();
            if (prefs.showClock()) h.postDelayed(() -> { if (coverClosed) showClock(); }, 700);
        } else {
            coverTurnedScreenOff = false;
        }
    }

    private void onCoverOpened() {
        boolean clockWasUp = ClockActivity.showing;
        ClockActivity.dismiss();
        if (!prefs.wakeOnOpen()) return;
        if (clockWasUp || pm.isInteractive()) return; // already on: lock screen is showing
        if (!prefs.wakeAlways() && !coverTurnedScreenOff) return;
        coverTurnedScreenOff = false;
        wakeScreen();
    }

    /** Same as pressing the power button. */
    void lockNow() {
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    private void showClock() {
        clockLaunchedAt = SystemClock.elapsedRealtime();
        Intent i = new Intent(this, ClockActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(i);
    }

    @SuppressWarnings("deprecation")
    private void wakeScreen() {
        PowerManager.WakeLock w = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "flipcover:wake");
        w.acquire(1500);
        // Backup for phones that ignore the wake lock flag.
        h.postDelayed(() -> {
            if (!pm.isInteractive()) {
                startActivity(new Intent(this, WakeActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            }
        }, 300);
    }

    private boolean inCall() {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        int m = am.getMode();
        return m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION
                || m == AudioManager.MODE_RINGTONE;
    }

    /** Without a wake-up sensor we must keep the CPU awake while the screen is off. */
    private void updateCpuLock() {
        if (prox == null || prox.isWakeUpSensor()) return;
        if (cpuLock == null) {
            cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "flipcover:sensor");
            cpuLock.setReferenceCounted(false);
        }
        if (!pm.isInteractive()) cpuLock.acquire();
        else if (cpuLock.isHeld()) cpuLock.release();
    }

    private static void notifyUi() {
        Runnable r = stateListener;
        if (r != null) new Handler(Looper.getMainLooper()).post(r);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
