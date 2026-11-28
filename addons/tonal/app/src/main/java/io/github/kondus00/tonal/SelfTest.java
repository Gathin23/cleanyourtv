package io.github.kondus00.tonal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Map;

/**
 * The effect test: plays pink noise through the effect and switches one setting at a time on a fixed beat, then puts
 * the owner's settings back. A phone measures the real sound with its microphone (fxtest.html): the TV's own
 * Visualizer reads the mix before the effect, so it cannot tell what the effect does.
 *
 * Beat: the noise starts at once, the first step 1.2 s later, then one step every STEP_MS.
 * The shell can start it too: am broadcast -n io.github.kondus00.tonal/.SelfTest
 */
public class SelfTest extends BroadcastReceiver {

    static final String TAG = "SoundFxTest";
    static final long LEAD_MS = 1200, STEP_MS = 2400;
    static final String[] STEPS = {"off", "flat", "bass", "loudness", "voice", "punch", "leveling"};
    private static volatile boolean running;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if ("dump".equals(intent.getStringExtra("do"))) {
            Log.i(TAG, "prefs " + new java.util.TreeMap<>(SoundEngine.get(ctx).prefs.getAll()));
            return;
        }
        start(ctx);
    }

    /** Starts the sequence in the background; false if one is already running. */
    static synchronized boolean start(Context ctx) {
        if (running) return false;
        running = true;
        Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try { run(app); } catch (Throwable t) { Log.w(TAG, "test failed", t); } finally { running = false; }
        }, "fx-selftest").start();
        return true;
    }

    private interface Step { void apply(SoundEngine e); }

    private static void run(Context ctx) throws Exception {
        SoundEngine e = SoundEngine.get(ctx);
        Map<String, ?> saved = new java.util.HashMap<>(e.prefs.getAll());
        Log.i(TAG, "saved " + new java.util.TreeMap<>(saved));
        Step base = x -> {
            x.setEnabled(true); x.setManual("flat"); x.setLoudnessLevel(0); x.setVoice(false); x.setPunch(false);
            x.setLeveling(false); x.setNightSchedule(false); x.setRoomOn(false);
        };
        Step[] steps = {
                x -> { base.apply(x); x.setEnabled(false); },
                base,
                x -> { base.apply(x); x.setManual("bass"); },
                x -> { base.apply(x); x.setLoudnessLevel(3); },
                x -> { base.apply(x); x.setVoice(true); },
                x -> { base.apply(x); x.setPunch(true); },
                x -> { base.apply(x); x.setLeveling(true); },
        };
        long t0 = System.currentTimeMillis();
        RoomNoise.play(ctx, (LEAD_MS + steps.length * STEP_MS) / 1000f + 0.5f, true);
        try {
            for (int s = 0; s < steps.length; s++) {
                long at = t0 + LEAD_MS + s * STEP_MS;
                long wait = at - System.currentTimeMillis();
                if (wait > 0) Thread.sleep(wait);
                steps[s].apply(e);
                Log.i(TAG, "step " + STEPS[s]);
            }
            Thread.sleep(STEP_MS);
        } finally {
            restore(e, saved);
            Log.i(TAG, "done, settings restored " + new java.util.TreeMap<>(e.prefs.getAll()));
        }
    }

    @SuppressWarnings("unchecked")
    private static void restore(SoundEngine e, Map<String, ?> saved) {
        SharedPreferences.Editor ed = e.prefs.edit().clear();
        for (Map.Entry<String, ?> en : saved.entrySet()) {
            Object val = en.getValue();
            if (val instanceof Boolean) ed.putBoolean(en.getKey(), (Boolean) val);
            else if (val instanceof Integer) ed.putInt(en.getKey(), (Integer) val);
            else if (val instanceof Long) ed.putLong(en.getKey(), (Long) val);
            else if (val instanceof Float) ed.putFloat(en.getKey(), (Float) val);
            else if (val instanceof String) ed.putString(en.getKey(), (String) val);
        }
        ed.commit();
        e.apply();
    }
}
