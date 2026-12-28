package io.github.magicdude4eva.cuckooclock;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.Calendar;

/** Plays the {@link Voice}. Off until it is switched on, and the hours are never called between 22:00 and 8:00. */
final class Sound {

    private static AudioTrack track;
    private static short[] made;
    private static long quietAt;

    private Sound() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cuckoo", Context.MODE_PRIVATE);
    }

    static boolean on(Context c) {
        return prefs(c).getBoolean("sound", false);
    }

    /** Switches the sound; when it goes on the cuckoo calls once. */
    static boolean toggle(Context c) {
        boolean on = !on(c);
        prefs(c).edit().putBoolean("sound", on).apply();
        stop();
        if (on) play();
        return on;
    }

    static void call(Context c) {
        if (c == null) return;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        AudioManager audio = c.getSystemService(AudioManager.class);
        if (!on(c) || hour < 8 || hour >= 22 || audio == null) return;
        // Not over music; but the tail of the last call is no music.
        if (System.currentTimeMillis() > quietAt + 1000 && audio.isMusicActive()) return;
        play();
    }

    private static void play() {
        stop();
        if (made == null) made = Voice.samples();
        short[] s = made;
        quietAt = System.currentTimeMillis() + s.length * 1000L / Voice.RATE;
        try {
            AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(Voice.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2).build();
            track = t;
            t.write(s, 0, s.length);
            t.play();
        } catch (RuntimeException e) {
            stop();                                                      // no sound is no reason to lose the picture
        }
    }

    static void stop() {
        if (track != null) track.release();
        track = null;
    }
}
