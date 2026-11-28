package io.github.kondus00.tonal;

import android.media.audiofx.Visualizer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Live spectrum of the TV's output mix (Visualizer on session 0; needs RECORD_AUDIO, nothing is recorded or kept).
 * Runs only while something watches it (the TV screen or a phone page), and stops when the last one leaves.
 * Bands are logarithmic, 30 Hz to 16 kHz, each 0..1.
 */
final class Spectrum {

    interface Listener { void onBands(float[] bands); }

    static final int BANDS = 32;
    private static final float F_MIN = 30f, F_MAX = 16000f, FLOOR_DB = -60f;

    private static Spectrum instance;
    static synchronized Spectrum get() {
        if (instance == null) instance = new Spectrum();
        return instance;
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private final float[] smooth = new float[BANDS];
    private volatile float[] latest = new float[BANDS];
    private Visualizer vis;
    private int samplingRate = 48000;
    private boolean failed;

    float[] latest() { return latest; }
    boolean failed() { return failed; }

    synchronized void add(Listener l) {
        listeners.add(l);
        if (vis == null) start();
    }

    synchronized void remove(Listener l) {
        listeners.remove(l);
        if (listeners.isEmpty()) stop();
    }

    private void start() {
        try {
            vis = new Visualizer(0);
            vis.setEnabled(false);
            int[] range = Visualizer.getCaptureSizeRange();
            vis.setCaptureSize(Math.min(1024, range[1]));
            vis.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED);
            samplingRate = Math.max(8000, vis.getSamplingRate() / 1000);
            vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer v, byte[] w, int rate) { }
                @Override public void onFftDataCapture(Visualizer v, byte[] fft, int rate) { onFft(fft); }
            }, Math.min(Visualizer.getMaxCaptureRate(), 20000), false, true);
            vis.setEnabled(true);
            failed = false;
        } catch (RuntimeException e) {
            // No RECORD_AUDIO, or the firmware has no visualizer for the mix.
            Log.w(SoundEngine.TAG, "spectrum unavailable", e);
            failed = true;
            vis = null;
        }
    }

    private void stop() {
        if (vis == null) return;
        try { vis.setEnabled(false); vis.release(); } catch (RuntimeException ignored) { }
        vis = null;
        java.util.Arrays.fill(smooth, 0f);
        latest = new float[BANDS];
    }

    private void onFft(byte[] fft) {
        int n = fft.length / 2;   // bins 0..n, each samplingRate/2/n Hz wide
        float binHz = samplingRate / 2f / n;
        float[] out = new float[BANDS];
        for (int b = 0; b < BANDS; b++) {
            float lo = (float) (F_MIN * Math.pow(F_MAX / F_MIN, b / (double) BANDS));
            float hi = (float) (F_MIN * Math.pow(F_MAX / F_MIN, (b + 1) / (double) BANDS));
            int i0 = Math.max(1, (int) (lo / binHz)), i1 = Math.max(i0, Math.min(n - 1, (int) (hi / binHz)));
            float peak = 0f;
            for (int i = i0; i <= i1; i++) {
                float re = fft[2 * i], im = fft[2 * i + 1];
                peak = Math.max(peak, re * re + im * im);
            }
            float db = peak > 0 ? (float) (10 * Math.log10(peak / (128f * 128f))) : FLOOR_DB;
            // Headroom: a loud band reaches about 80% of the height instead of pinning the top edge.
            float v = Math.max(0f, Math.min(1f, (db - FLOOR_DB) / -FLOOR_DB * 0.8f - 0.08f));
            // Fast rise, slow fall: reads as motion rather than flicker.
            smooth[b] = v > smooth[b] ? v : smooth[b] * 0.82f + v * 0.18f;
            out[b] = smooth[b];
        }
        latest = out;
        List<Listener> copy;
        synchronized (this) { copy = new ArrayList<>(listeners); }
        main.post(() -> { for (Listener l : copy) l.onBands(out); });
    }
}
