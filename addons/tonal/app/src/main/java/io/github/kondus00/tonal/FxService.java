package io.github.kondus00.tonal;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.os.Build;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps the effect alive in the background and after a reboot (Android starts enabled accessibility services at
 * boot). It reads no screen content and filters no keys: from window changes it takes only the package name, for
 * the app profiles. It also re-checks the night schedule every minute and runs the phone page when that is on.
 *
 * Offloaded audio: some apps send Dolby Digital Plus to a compress-offload output that the chip decodes past the
 * mix. Enabling a non-offloadable effect for a moment invalidates such a track and the player reopens it as PCM
 * through the mixer (the approach of JPabloLazo/android-tv-digital-volume, MIT).
 */
public class FxService extends AccessibilityService {

    private static final long REARM_DELAY_MS = 1500, REARM_HOLD_MS = 300, REARM_QUIET_MS = 6000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Integer> playing = new HashSet<>();
    private SoundEngine engine;
    private AudioManager am;
    private long lastRearm = -1;
    private boolean lastNight;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsChanged = (p, k) -> {
        if ("web".equals(k)) syncWeb();
    };

    private final Runnable minute = new Runnable() {
        @Override public void run() {
            boolean night = engine.nightNow();
            if (night != lastNight) { lastNight = night; engine.apply(); }
            main.postDelayed(this, 60_000);
        }
    };

    /** Which output media plays on now, as a profile name. */
    private String outputType() {
        List<AudioDeviceInfo> devices = null;
        if (Build.VERSION.SDK_INT >= 33) {
            devices = am.getAudioDevicesForAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
        }
        if (devices == null || devices.isEmpty()) devices = java.util.Arrays.asList(am.getDevices(AudioManager.GET_DEVICES_OUTPUTS));
        String best = "tv";
        int rank = 0;
        for (AudioDeviceInfo d : devices) {
            String t; int r;
            switch (d.getType()) {
                case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: case 26 /* BLE_HEADSET */: case 27 /* BLE_SPEAKER */:
                    t = "bt"; r = 5; break;
                case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                    t = "wired"; r = 4; break;
                case AudioDeviceInfo.TYPE_USB_DEVICE: case AudioDeviceInfo.TYPE_USB_HEADSET:
                    t = "usb"; r = 4; break;
                case AudioDeviceInfo.TYPE_HDMI_ARC: case 29 /* HDMI_EARC */:
                    t = "arc"; r = 3; break;
                case AudioDeviceInfo.TYPE_LINE_DIGITAL:
                    t = "spdif"; r = 2; break;
                case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:
                    t = "tv"; r = 1; break;
                default:
                    continue;
            }
            if (r > rank) { rank = r; best = t; }
        }
        return best;
    }

    private void syncOutput() {
        engine.setOutput(outputType());
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        engine.setVolume(am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max);
    }

    private final AudioDeviceCallback devicesChanged = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { main.postDelayed(FxService.this::syncOutput, 500); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) { main.postDelayed(FxService.this::syncOutput, 500); }
    };

    private final BroadcastReceiver volumeChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { syncOutput(); }
    };

    @Override
    protected void onServiceConnected() {
        engine = SoundEngine.get(this);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        engine.migrateLegacy();
        syncOutput();
        engine.apply();
        lastNight = engine.nightNow();
        engine.prefs.registerOnSharedPreferenceChangeListener(prefsChanged);
        am.registerAudioPlaybackCallback(playbackCallback, main);
        am.registerAudioDeviceCallback(devicesChanged, main);
        IntentFilter vf = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(volumeChanged, vf, Context.RECEIVER_EXPORTED);
        else registerReceiver(volumeChanged, vf);
        main.postDelayed(minute, 60_000);
        syncWeb();
        Log.i(SoundEngine.TAG, "service connected");
    }

    private void syncWeb() {
        if (engine.prefs.getBoolean("web", false)) WebServer.get(this).start(); else WebServer.get(this).stop();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    private final AudioManager.AudioPlaybackCallback playbackCallback = new AudioManager.AudioPlaybackCallback() {
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
            Set<Integer> now = new HashSet<>();
            boolean started = false;
            for (AudioPlaybackConfiguration c : configs) {
                if (c.getAudioAttributes().getUsage() != AudioAttributes.USAGE_MEDIA) continue;
                int id = c.hashCode();
                now.add(id);
                if (!playing.contains(id)) started = true;
            }
            playing.clear();
            playing.addAll(now);
            boolean recovering = lastRearm >= 0 && SystemClock.uptimeMillis() - lastRearm < REARM_QUIET_MS;
            if (started && !recovering && engine.active()) {
                main.removeCallbacks(rearm);
                main.postDelayed(rearm, REARM_DELAY_MS);
            }
        }
    };

    private final Runnable rearm = () -> {
        if (!engine.active()) return;
        try {
            LoudnessEnhancer nudge = new LoudnessEnhancer(0);
            nudge.setTargetGain(0);
            nudge.setEnabled(true);
            lastRearm = SystemClock.uptimeMillis();
            main.postDelayed(() -> { nudge.setEnabled(false); nudge.release(); }, REARM_HOLD_MS);
        } catch (RuntimeException e) {
            Log.w(SoundEngine.TAG, "rearm failed", e);
        }
    };

    @Override public void onInterrupt() { }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (am != null) {
            am.unregisterAudioPlaybackCallback(playbackCallback);
            am.unregisterAudioDeviceCallback(devicesChanged);
            try { unregisterReceiver(volumeChanged); } catch (RuntimeException ignored) { }
        }
        if (engine != null) {
            engine.prefs.unregisterOnSharedPreferenceChangeListener(prefsChanged);
            engine.release();
        }
        WebServer.get(this).stop();
        super.onDestroy();
    }
}
