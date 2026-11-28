package com.gathin.tvhome;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.audiofx.Visualizer;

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
    private Visualizer visualizer;
    private float peak = MIN_PEAK;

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
            visualizer.setDataCaptureListener(this, Visualizer.getMaxCaptureRate(), true, true);
            visualizer.setEnabled(true);
            return true;
        } catch (RuntimeException e) {
            stop();
            return false;
        }
    }

    void stop() {
        if (visualizer == null) return;
        try {
            visualizer.setEnabled(false);
        } catch (RuntimeException ignored) {
            // Already released by the audio server; release() below still frees our side.
        }
        visualizer.release();
        visualizer = null;
        java.util.Arrays.fill(bands, 0f);
        java.util.Arrays.fill(wave, 0f);
        peak = MIN_PEAK;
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
