package com.gathin.tvhome.prayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.session.MediaController;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.Collections;
import java.util.List;

/** Shows the strip, or the adhan: pauses the playing app, sounds, and resumes that app when it is over. */
public class AdhanService extends Service {
    private static final String TAG = "Prayer.Adhan";
    private static final long STRIP_MS = 15_000, SILENT_MS = 60_000, LIMIT_MS = 10 * 60_000L, COVER_MS = 800;

    private final Handler main = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private WindowManager windows;
    private AudioManager audio;
    private View strip, screen;
    private MediaPlayer player;
    private AudioFocusRequest focus;
    private PowerManager.WakeLock wake;
    private List<MediaController> paused = Collections.emptyList();
    private boolean adhan, listening, held;

    /** Home is not a key an app receives, and Power turns the screen off: both end the adhan, and nothing is resumed. */
    private final BroadcastReceiver leaving = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String reason = i.getStringExtra("reason");
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction()) || "homekey".equals(reason) || "recentapps".equals(reason)
                    || "assist".equals(reason)) stopAdhan(false);
        }
    };

    @Override
    public void onCreate() {
        prefs = new Prefs(this);
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("adhan", "الأذان", NotificationManager.IMPORTANCE_LOW));
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        startForeground(1, new Notification.Builder(this, "adhan").setSmallIcon(R.drawable.moon)
                .setContentTitle("مواقيت الصلاة").build());
        if (i == null) {
            done();
            return START_NOT_STICKY;
        }
        int prayer = Math.max(0, Math.min(4, i.getIntExtra("prayer", 0)));
        long time = i.getLongExtra("time", System.currentTimeMillis());
        if (i.getBooleanExtra("strip", false)) showStrip(prayer, time);
        else if (!adhan) startAdhan(prayer, time, i.getBooleanExtra("test", false));
        return START_NOT_STICKY;
    }

    // ---- ten minutes before ------------------------------------------------------------------------

    private void showStrip(int prayer, long time) {
        if (adhan || !Settings.canDrawOverlays(this)) {
            done();
            return;
        }
        removeStrip();
        int minutes = Math.max(1, Math.round((time - System.currentTimeMillis()) / 60_000f));
        strip = Screens.strip(this, prayer, minutes, time);
        // Takes no key and no focus: whatever is on screen goes on.
        WindowManager.LayoutParams lp = window(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        lp.width = lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
        lp.y = Ui.px(this, 28);
        if (!add(strip, lp)) strip = null;
        main.postDelayed(this::endStrip, STRIP_MS);
    }

    private void endStrip() {
        removeStrip();
        done();
    }

    private void removeStrip() {
        if (strip != null) windows.removeView(strip);
        strip = null;
    }

    // ---- the adhan ---------------------------------------------------------------------------------

    @SuppressWarnings("deprecation")   // the only wake lock that turns a screen on without an activity
    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")   // Android before 13 has no such flag
    private void startAdhan(int prayer, long time, boolean test) {
        removeStrip();
        adhan = true;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (!pm.isInteractive()) {
            wake = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "prayer:adhan");
            wake.acquire(LIMIT_MS);
        }
        // Ask first, so the players still say "playing"; losing the sound would pause some of them by itself.
        if (prefs.pause()) paused = PlayingApps.pause(this);
        AudioAttributes attributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(change -> { }, main).build();
        audio.requestAudioFocus(focus);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction("android.intent.action.CLOSE_SYSTEM_DIALOGS");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(leaving, filter, RECEIVER_EXPORTED);
        else registerReceiver(leaving, filter);
        listening = true;
        if (Settings.canDrawOverlays(this)) {
            screen = Screens.adhan(this, prayer, time, prefs.city(), test, this::key);
            WindowManager.LayoutParams lp = window(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            lp.format = android.graphics.PixelFormat.OPAQUE;
            if (add(screen, lp)) screen.requestFocus();
            else screen = null;
        }
        main.postDelayed(() -> {
            if (paused.stream().anyMatch(PlayingApps::cannotPause)) CoverActivity.show(this);
        }, COVER_MS);
        main.postDelayed(() -> report(), 3_000);
        main.postDelayed(() -> stopAdhan(true), LIMIT_MS);
        sound(prefs.voice(prayer == 0), attributes);
    }

    private void sound(String voice, AudioAttributes attributes) {
        player = new MediaPlayer();
        try {
            player.setAudioAttributes(attributes);
            if (Voices.open(this, voice, player)) {
                float v = prefs.volume() / 100f;
                player.setVolume(v * v, v * v);   // closer to how loud it sounds than a straight line
                player.setOnCompletionListener(p -> stopAdhan(true));
                player.setOnErrorListener((p, what, extra) -> {
                    Log.w(TAG, "the sound failed: " + what);
                    quiet();
                    return true;
                });
                player.setOnPreparedListener(p -> { if (!held) p.start(); });
                player.prepareAsync();
                return;
            }
        } catch (Exception e) {
            Log.w(TAG, "no sound: " + e);
        }
        quiet();
    }

    /** No sound: the screen stays a minute. */
    private void quiet() {
        release();
        main.postDelayed(() -> stopAdhan(true), SILENT_MS);
    }

    /** What happened to the app that was playing, for the settings screen. */
    private void report() {
        if (!adhan) return;
        StringBuilder s = new StringBuilder();
        for (MediaController c : paused) {
            CharSequence name;
            try {
                name = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(c.getPackageName(), 0));
            } catch (Exception e) {
                name = c.getPackageName();
            }
            s.append(s.length() > 0 ? "، " : "").append(name).append(PlayingApps.isPaused(c) ? " (توقّف)"
                    : CoverActivity.shown() ? " (أُسكت)" : " (لم يتوقف)");
        }
        prefs.set("last_paused", s.length() == 0 ? "لا تطبيق يعرض نفسه للإيقاف" : s.toString());
        Log.i(TAG, "paused: " + s);
    }

    /** Every key ends the adhan, except the volume keys and play/pause. */
    private boolean key(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
                int by = e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE
                        : e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_TOGGLE_MUTE;
                if (down && (by != AudioManager.ADJUST_TOGGLE_MUTE || e.getRepeatCount() == 0))
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, by, AudioManager.FLAG_SHOW_UI);
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                if (down && e.getRepeatCount() == 0) hold(e.getKeyCode());
                return true;
            default:
                // Silence at once; the window goes on release, so the app under it never sees half a press.
                if (down) release();
                else stopAdhan(true);
                return true;
        }
    }

    private void hold(int key) {
        if (player == null) return;
        held = key == KeyEvent.KEYCODE_MEDIA_PAUSE || key != KeyEvent.KEYCODE_MEDIA_PLAY && !held;
        try {
            if (held && player.isPlaying()) player.pause();
            else if (!held && !player.isPlaying()) player.start();
        } catch (IllegalStateException ignored) {   // still opening: onPrepared looks at held
        }
    }

    private void release() {
        if (player != null) player.release();
        player = null;
    }

    private void stopAdhan(boolean resume) {
        if (!adhan) return;
        adhan = false;
        main.removeCallbacksAndMessages(null);
        release();
        CoverActivity.hide();
        if (screen != null) windows.removeView(screen);
        screen = null;
        if (listening) unregisterReceiver(leaving);
        listening = false;
        if (focus != null) audio.abandonAudioFocusRequest(focus);
        List<MediaController> mine = paused;
        paused = Collections.emptyList();
        if (resume && !mine.isEmpty()) {
            // Some players go on by themselves when they get the sound back: look again after a moment.
            main.postDelayed(() -> {
                PlayingApps.resume(mine);
                done();
            }, 700);
        } else done();
    }

    private void done() {
        if (adhan || strip != null) return;
        if (wake != null && wake.isHeld()) wake.release();
        wake = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        stopAdhan(false);
        main.removeCallbacksAndMessages(null);
        removeStrip();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    private WindowManager.LayoutParams window(int flags) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                android.graphics.PixelFormat.TRANSLUCENT);
        lp.setTitle("Prayer");
        return lp;
    }

    private boolean add(View v, WindowManager.LayoutParams lp) {
        try {
            windows.addView(v, lp);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "could not draw over the app: " + e);
            return false;
        }
    }
}
