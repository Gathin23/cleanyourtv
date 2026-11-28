package io.github.kondus00.tonal;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.util.Log;

import java.util.Random;

/**
 * The room measurement's test signal: pink noise (equal energy in every octave) for a few seconds, played with
 * the effect switched off so the phone hears the room and the speakers as they are. It asks for transient audio
 * focus, so music that was playing pauses and comes back afterwards.
 */
final class RoomNoise {

    private static final int RATE = 48000;
    private static volatile boolean playing;

    private RoomNoise() { }

    static boolean playing() { return playing; }

    /** Plays for the given seconds on a background thread; ignored while a measurement is already playing. */
    static synchronized void play(Context ctx, float seconds) { play(ctx, seconds, false); }

    /** keepEffect: play through the effect (the self-test), instead of switching it off (the room measurement). */
    static synchronized void play(Context ctx, float seconds, boolean keepEffect) {
        if (playing) return;
        playing = true;
        Context app = ctx.getApplicationContext();
        new Thread(() -> run(app, Math.max(2f, Math.min(60f, seconds)), keepEffect), "fx-room-noise").start();
    }

    private static void run(Context ctx, float seconds, boolean keepEffect) {
        SoundEngine engine = SoundEngine.get(ctx);
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        AudioFocusRequest focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs).build();
        AudioTrack track = null;
        try {
            am.requestAudioFocus(focus);
            if (!keepEffect) engine.setMeasuring(true);
            int frames = (int) (seconds * RATE), fade = RATE / 5;
            short[] pcm = new short[frames * 2];
            Random rnd = new Random(7);
            // Paul Kellet's pink filter, scaled to about -16 dBFS RMS.
            double b0 = 0, b1 = 0, b2 = 0, b3 = 0, b4 = 0, b5 = 0, b6 = 0;
            for (int i = 0; i < frames; i++) {
                double w = rnd.nextGaussian() * 0.5;
                b0 = 0.99886 * b0 + w * 0.0555179; b1 = 0.99332 * b1 + w * 0.0750759;
                b2 = 0.96900 * b2 + w * 0.1538520; b3 = 0.86650 * b3 + w * 0.3104856;
                b4 = 0.55000 * b4 + w * 0.5329522; b5 = -0.7616 * b5 - w * 0.0168980;
                double pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362) * 0.11;
                b6 = w * 0.115926;
                double env = Math.min(1, Math.min(i, frames - 1 - i) / (double) fade);
                short v = (short) Math.max(-32767, Math.min(32767, pink * env * 32767 * 0.5));
                pcm[2 * i] = v;
                pcm[2 * i + 1] = v;
            }
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .build();
            track.write(pcm, 0, pcm.length);
            track.play();
            Thread.sleep((long) (seconds * 1000) + 200);
        } catch (Exception e) {
            Log.w(SoundEngine.TAG, "room noise failed", e);
        } finally {
            if (track != null) { try { track.stop(); } catch (Exception ignored) { } track.release(); }
            if (!keepEffect) engine.setMeasuring(false);
            am.abandonAudioFocusRequest(focus);
            playing = false;
        }
    }
}
