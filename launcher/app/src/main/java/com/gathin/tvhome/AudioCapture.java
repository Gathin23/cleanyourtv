package com.gathin.tvhome;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.audiofx.Visualizer;
import android.os.SystemClock;
import android.util.Log;

/**
 * The TV's output mix (audio session 0) as frequency bands and a waveform. Needs RECORD_AUDIO. Captured as played
 * and scaled by a slow automatic gain that follows the loudest moment of the last ten seconds or so: Android's
 * default normalizes every capture to full scale, which blows a soft passage up as big as a drop.
 */
final class AudioCapture implements Visualizer.OnDataCaptureListener {
    static final int BANDS = 48;
    private static final int CAPTURE_SIZE = 1024;
    /** Bins above this share of the spectrum are mostly hiss in music, so the bands stop there. */
    private static final float TOP_SHARE = 0.4f;
    private static final double FULL_SCALE = Math.log1p(128);
    /** Per capture (about 20 a second), so the reference loudness halves in roughly ten seconds. */
    private static final float PEAK_DECAY = 0.9965f;
    private static final float MIN_PEAK = 4f;

    final float[] bands = new float[BANDS];
    /** -1 to 1 after the automatic gain. */
    final float[] wave = new float[CAPTURE_SIZE];
    /** Reads the sound some ninety times a second instead of taking the twenty Android hands out, and finds beats in it. */
    private final boolean tight;
    final BeatDetector detector = new BeatDetector();
    /** Beats found since the start. */
    volatile int beats;
    private static final long LOOK_MS = 11;
    private static final double LOW_PASS_HZ = 130;
    private volatile Visualizer visualizer;
    private Thread looker;
    private float peak = MIN_PEAK;

    AudioCapture() {
        this(false);
    }

    AudioCapture(boolean tight) {
        this.tight = tight;
    }

    boolean start(Context ctx) {
        if (visualizer != null) return true;
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        try {
            visualizer = new Visualizer(0);
            visualizer.setCaptureSize(CAPTURE_SIZE);
            try {
                visualizer.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED);
            } catch (RuntimeException ignored) {
                // Normalized capture still works, only louder on soft passages.
            }
            if (!tight) visualizer.setDataCaptureListener(this, Visualizer.getMaxCaptureRate(), true, true);
            visualizer.setEnabled(true);
            if (tight) {
                Visualizer v = visualizer;
                looker = new Thread(() -> look(v), "AudioLook");
                looker.start();
            }
            return true;
        } catch (RuntimeException e) {
            stop();
            return false;
        }
    }

    void stop() {
        if (visualizer == null) return;
        Visualizer closing = visualizer;
        if (looker != null) {
            // The looks end before what they look at goes.
            visualizer = null;
            try {
                looker.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            looker = null;
        }
        try {
            closing.setEnabled(false);
        } catch (RuntimeException ignored) {
            // Already released by the audio server; release() below still frees our side.
        }
        closing.release();
        visualizer = null;
        java.util.Arrays.fill(bands, 0f);
        java.util.Arrays.fill(wave, 0f);
        peak = MIN_PEAK;
    }

    private void look(Visualizer v) {
        byte[] sound = new byte[CAPTURE_SIZE];
        byte[] fft = new byte[CAPTURE_SIZE];
        long last = SystemClock.elapsedRealtimeNanos();
        boolean other = false;
        try {
            int hz = v.getSamplingRate() / 1000;
            while (visualizer == v) {
                long now = SystemClock.elapsedRealtimeNanos();
                if (v.getWaveForm(sound) == Visualizer.SUCCESS) {
                    onWaveFormDataCapture(v, sound, hz);
                    float dt = Math.max(0.001f, Math.min(0.1f, (now - last) / 1e9f));
                    last = now;
                    if (attack(sound, hz, dt)) beats++;
                }
                // The spectrum every other time: it is for the eye, which does not need it faster.
                other = !other;
                if (other && v.getFft(fft) == Visualizer.SUCCESS) onFftDataCapture(v, fft, hz);
                long rest = LOOK_MS - (SystemClock.elapsedRealtimeNanos() - now) / 1_000_000;
                if (rest > 0) SystemClock.sleep(rest);
            }
        } catch (RuntimeException e) {
            Log.w("AudioCapture", "no more sound to look at", e);
        }
    }

    private boolean attack(byte[] sound, int hz, float dt) {
        double k = 1 - Math.exp(-2 * Math.PI * LOW_PASS_HZ / Math.max(8000, hz));
        double one = 0;
        double two = 0;
        double low = 0;
        double high = 0;
        // The filter needs a moment to settle.
        int from = sound.length / 5;
        for (int i = 0; i < sound.length; i++) {
            double x = ((sound[i] & 0xFF) - 128) / 128.0;
            one += (x - one) * k;
            two += (one - two) * k;
            if (i >= from) low += two * two;
            high += (x - one) * (x - one);
        }
        return detector.update((float) Math.sqrt(low / (sound.length - from)), (float) Math.sqrt(high / sound.length), dt);
    }

    float bass() {
        return (bands[0] + bands[1] + bands[2] + bands[3]) / 4f;
    }

    @Override
    public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int samplingRate) {
        int n = Math.min(waveform.length, wave.length);
        float loudest = 0;
        for (int i = 0; i < n; i++) loudest = Math.max(loudest, Math.abs((waveform[i] & 0xFF) - 128));
        peak = Math.max(MIN_PEAK, Math.max(loudest, peak * PEAK_DECAY));
        float gain = 1f / peak;
        for (int i = 0; i < n; i++) wave[i] = ((waveform[i] & 0xFF) - 128) * gain;
    }

    @Override
    public void onFftDataCapture(Visualizer v, byte[] fft, int samplingRate) {
        float gain = 128f / peak;
        int bins = (int) (fft.length / 2 * TOP_SHARE);
        int lo = 1;
        for (int b = 0; b < BANDS; b++) {
            int hi = Math.max(lo + 1, (int) Math.round(Math.pow(bins, (b + 1) / (double) BANDS)));
            float loudest = 0;
            for (int k = lo; k < hi && 2 * k + 1 < fft.length; k++) {
                float re = fft[2 * k];
                float im = fft[2 * k + 1];
                loudest = Math.max(loudest, re * re + im * im);
            }
            bands[b] = (float) Math.min(1, Math.log1p(Math.sqrt(loudest) * gain) / FULL_SCALE);
            lo = hi;
        }
    }
}
