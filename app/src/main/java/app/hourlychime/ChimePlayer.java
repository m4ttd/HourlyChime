package app.hourlychime;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/** Synthesises short, gentle chime sounds on the fly (no audio files needed). */
final class ChimePlayer {
    private static final int RATE = 44100;

    private ChimePlayer() {}

    /** A note: frequency, start time (s), length (s), loudness. */
    private static void addTone(float[] buf, double freq, double start, double len,
                                double amp, double[] partials, double decay) {
        int s0 = (int) (start * RATE);
        int n = (int) (len * RATE);
        for (int i = 0; i < n && s0 + i < buf.length; i++) {
            double t = (double) i / RATE;
            double attack = Math.min(1.0, t / 0.006);                 // 6 ms fade-in, no click
            double release = Math.min(1.0, (len - t) / 0.03);        // 30 ms fade-out
            double env = attack * release * Math.exp(-t * decay);
            double v = 0;
            for (int k = 0; k < partials.length; k += 2) {
                // Higher partials die away faster, like a real bell
                v += partials[k + 1] * Math.sin(2 * Math.PI * freq * partials[k] * t)
                        * Math.exp(-t * decay * partials[k] * 0.6);
            }
            buf[s0 + i] += (float) (amp * env * v);
        }
    }

    private static final double[] SOFT = {1, 1.0, 2, 0.25, 3, 0.08};
    private static final double[] BELL = {1, 1.0, 2.0, 0.5, 2.76, 0.35, 5.4, 0.15};
    private static final double[] PURE = {1, 1.0};

    static float[] render(int sound) {
        float[] b;
        switch (sound) {
            case 1: // Two-tone (ding-dong)
                b = new float[(int) (RATE * 1.9)];
                addTone(b, 659.25, 0.00, 1.1, 0.55, SOFT, 3.0);   // E5
                addTone(b, 523.25, 0.45, 1.4, 0.55, SOFT, 2.5);   // C5
                break;
            case 2: // Bell
                b = new float[(int) (RATE * 2.2)];
                addTone(b, 880.0, 0.0, 2.2, 0.45, BELL, 2.2);
                break;
            case 3: // Short beep
                b = new float[(int) (RATE * 0.25)];
                addTone(b, 1000.0, 0.0, 0.2, 0.5, PURE, 1.0);
                break;
            case 4: // Rising notes C-E-G
                b = new float[(int) (RATE * 1.6)];
                addTone(b, 523.25, 0.00, 0.9, 0.45, SOFT, 3.5);
                addTone(b, 659.25, 0.18, 0.9, 0.45, SOFT, 3.5);
                addTone(b, 783.99, 0.36, 1.2, 0.45, SOFT, 3.0);
                break;
            default: // Soft chime
                b = new float[(int) (RATE * 1.6)];
                addTone(b, 1046.5, 0.0, 1.6, 0.5, SOFT, 3.0);     // C6
                break;
        }
        return b;
    }

    /**
     * Plays the chosen chime. 'done' runs on the main thread once playback has finished.
     * When asAlarm is true the sound uses the alarm channel, so it is heard even in silent mode.
     */
    static void play(int sound, int volumePercent, boolean asAlarm, Runnable done) {
        float[] f = render(sound);
        short[] pcm = new short[f.length];
        for (int i = 0; i < f.length; i++) {
            float v = Math.max(-1f, Math.min(1f, f[i]));
            pcm[i] = (short) (v * 32767);
        }
        AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(asAlarm ? AudioAttributes.USAGE_ALARM
                                              : AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .build();
            track.write(pcm, 0, pcm.length);
            float vol = Math.max(0f, Math.min(1f, volumePercent / 100f));
            track.setVolume(vol * vol); // perceptual curve
            track.play();
        } catch (Exception e) {
            if (done != null) done.run();
            return;
        }
        final AudioTrack t = track;
        long ms = pcm.length * 1000L / RATE + 150;
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try { t.stop(); } catch (Exception ignored) {}
            t.release();
            if (done != null) done.run();
        }, ms);
    }
}
