package io.github.betelheize.soundcheck;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRouting;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import java.util.ArrayDeque;

/**
 * One stream from the start of a test to its end, silence included, so that every ring can be put on an exact frame.
 * It asks for audio focus, never touches the volume, and is made anew for each test.
 */
final class Sound implements Runnable, AudioRouting.OnRoutingChangedListener {

    interface Ended {
        /** Another app took the sound, or the output changed: this Sound is of no more use. */
        void ended(boolean outputChanged);
    }

    private static final String TAG = "SoundCheck";
    /** A strike the screen or the TV says nothing about for this long is written down without it. */
    private static final long UNSEEN = 1000 * AudioClock.MS;

    private final AudioManager manager;
    private final Ended owner;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Mixer mixer = new Mixer();
    private final ArrayDeque<Strike> unproved = new ArrayDeque<>();
    private final AudioTimestamp stamp = new AudioTimestamp();
    private final int rate;
    private final Timing timing;
    private AudioFocusRequest focus;
    private AudioTrack track;
    private Thread thread;
    private AudioDeviceInfo output;
    private volatile float[] dropBell, darkBell;
    private volatile boolean running;
    private volatile int latePictures;
    private int underruns;

    Sound(Context context, Ended owner) {
        manager = context.getSystemService(AudioManager.class);
        this.owner = owner;
        int native_ = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        rate = native_ >= 44100 && native_ <= 96000 ? native_ : 48000;
        timing = new Timing(rate);
    }

    /** False if another app keeps the sound or the TV gives no stream. */
    boolean start() {
        AudioAttributes use = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(use)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(change -> {
                    if (change < 0) end(false);
                }, main).build();
        if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focus = null;
            return false;
        }
        try {
            int least = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder().setAudioAttributes(use)
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(Math.max(2 * least, rate / 10 * 4)).build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) throw new IllegalStateException("no stream");
        } catch (RuntimeException e) {
            Log.w(TAG, "no audio stream", e);
            stop();
            return false;
        }
        track.addOnRoutingChangedListener(this, main);
        running = true;
        thread = new Thread(this, "sound");
        thread.start();
        return true;
    }

    /** Silence at once. Safe to call twice. */
    void stop() {
        running = false;
        if (track != null) {
            track.removeOnRoutingChangedListener(this);
            if (track.getState() == AudioTrack.STATE_INITIALIZED) {
                track.setVolume(0);
                track.pause();
                track.flush();
            }
            if (thread != null) {
                try {
                    thread.join(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            track.release();
            track = null;
        }
        if (focus != null) manager.abandonAudioFocusRequest(focus);
        focus = null;
    }

    private void end(boolean outputChanged) {
        if (!running) return;
        running = false;
        owner.ended(outputChanged);
    }

    @Override
    public void onRoutingChanged(AudioRouting router) {
        AudioDeviceInfo now = router.getRoutedDevice();
        if (now == null) return;
        if (output != null && output.getId() != now.getId()) end(true);
        output = now;
    }

    /** Whether a strike can be planned: the stream's timing is known, or has been waited for long enough. */
    boolean ready() {
        return running && timing.trust(System.nanoTime()) != null;
    }

    /** False for a ring the TV reported at another time than planned, or one whose timing is better known by now. */
    boolean good(Strike strike) {
        return timing.good(strike, System.nanoTime());
    }

    /** Whether the volume is at nothing. It is only read, never set. */
    boolean silent() {
        return !manager.isVolumeFixed() && (manager.isStreamMute(AudioManager.STREAM_MUSIC)
                || manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0);
    }

    void latePictures(int count) {
        latePictures = count;
    }

    /** Plans a strike and lays its ring into the stream, or null if that cannot be done now. */
    Strike strike(long wanted, int shift, long grid, long period, boolean dark, float left, float right) {
        long now = System.nanoTime();
        Timing.Trust trust = timing.trust(now);
        if (trust == null) return null;
        Strike plan = timing.plan(trust, wanted, now, shift, grid, period, mixer.done() + rate / 50);
        if (dark) plan.shown = -1;
        if (!mixer.ring(dark ? darkBell : dropBell, plan.frame, left, right)) return null;
        synchronized (unproved) {
            unproved.add(plan);
        }
        return plan;
    }

    /** The same drop, ringing at another shift, or null if its ring has begun or would have had to. */
    Strike move(Strike from, int shift) {
        Strike to = from.moved(shift, rate);
        if (!mixer.move(from.frame, to.frame)) return null;
        synchronized (unproved) {
            unproved.remove(from);
            unproved.add(to);
        }
        return to;
    }

    /** The rings that have not begun are not played after all; false if there were none. */
    boolean forget() {
        if (!mixer.forget()) return false;
        synchronized (unproved) {
            unproved.removeIf(strike -> strike.frame >= mixer.done());
        }
        return true;
    }

    @Override
    public void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        AudioTrack to = track;                                            // now: stop() may not wait for the bells
        dropBell = Bell.drop(rate);
        if (running) darkBell = Bell.dark(rate);
        if (!running) return;
        short[] block = new short[rate / 100 * 2];
        long written = 0, asked = 0;
        try {
            to.play();
            timing.restart(System.nanoTime());
            while (running) {
                mixer.next(block);
                int n = to.write(block, 0, block.length);
                if (n < 0) {                                              // the output is gone
                    main.post(() -> end(true));
                    return;
                }
                written += n / 2;
                long now = System.nanoTime();
                if (running && now - asked > 100 * AudioClock.MS) {
                    asked = now;
                    listen(to, written, now);
                }
            }
        } catch (IllegalStateException e) {
            main.post(() -> end(true));
        }
    }

    /** Asks the stream where it is, and holds each strike to its plan once it has been heard and seen. */
    private void listen(AudioTrack to, long written, long now) {
        int gaps = to.getUnderrunCount();
        if (gaps != underruns) {                                          // silence was put in: every frame moved
            underruns = gaps;
            timing.restart(now);
            return;
        }
        boolean fresh = to.getTimestamp(stamp) && timing.report(stamp.framePosition, stamp.nanoTime, written, now);
        timing.position(to.getPlaybackHeadPosition(), written, now);
        Strike due;
        long reported = 0;
        synchronized (unproved) {
            due = unproved.peek();
            if (due == null || due.shown == 0 && now < due.picture + UNSEEN) return;
            if (fresh) {
                long since = AudioClock.unwrap(stamp.framePosition, written) - due.frame;
                if (since < 0) return;
                reported = stamp.nanoTime - Math.round(since * 1e9 / rate);
            } else if (now < due.audio + UNSEEN) {
                return;
            }
            unproved.remove();
        }
        if (fresh) timing.judge(due, reported);
        Log.d(TAG, "strike shift_ms=" + due.shift + " picture_ns=" + due.picture + " shown_ns=" + (due.shown > 0 ? due.shown : "none")
                + " audio_ns=" + due.audio + " reported_ns=" + (fresh ? reported : "none")
                + " off_us=" + (fresh ? (reported - due.audio) / 1000 : "none") + " frame=" + due.frame
                + " timing=" + due.trust + " late_pictures=" + latePictures);
    }
}
