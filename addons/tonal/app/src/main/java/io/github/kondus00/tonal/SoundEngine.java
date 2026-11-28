package io.github.kondus00.tonal;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.DynamicsProcessing;
import android.util.Log;

import java.util.Calendar;

/**
 * The effect and its settings: a 10-band equaliser, a 3-band compressor (volume levelling) and a limiter in one
 * DynamicsProcessing on the TV's output mix (session 0), so it reaches every app that plays through the mixer and
 * whatever output follows (speakers, HDMI ARC, optical). One instance per process, held alive by FxService.
 *
 * Which curve plays is decided in this order: off, the night schedule, the profile of the app in front (auto), the
 * preset picked by hand.
 */
final class SoundEngine {

    static final String TAG = "SoundFx";

    static final int BANDS = 10;
    static final int[] CENTRES = {31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    /** Upper edge of each band: the geometric middle between two centres. */
    private static final float[] EDGES = {44, 88, 177, 354, 707, 1414, 2828, 5657, 11314, 20000};
    static final int MIN_DB = -12, MAX_DB = 12;

    /** Room correction: 31 third-octave bands, 20 Hz to 20 kHz, measured with a phone (room.html). */
    static final int ROOM_BANDS = 31;
    static final float[] ROOM_CENTRES = new float[ROOM_BANDS];
    private static final float[] ROOM_EDGES = new float[ROOM_BANDS];
    static {
        for (int i = 0; i < ROOM_BANDS; i++) {
            ROOM_CENTRES[i] = (float) (1000 * Math.pow(2, (i - 17) / 3.0));
            ROOM_EDGES[i] = (float) Math.min(23000, ROOM_CENTRES[i] * Math.pow(2, 1 / 6.0));
        }
    }
    /** While the phone measures the room, the effect is off so the raw sound is measured. */
    private volatile boolean measuring;

    static final class Preset {
        final String id; final int name; final int[] gains; final boolean night;
        Preset(String id, int name, boolean night, int... gains) {
            this.id = id; this.name = name; this.night = night; this.gains = gains;
        }
    }

    static final Preset[] BUILT_IN = {
            new Preset("flat", R.string.preset_flat, false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            new Preset("cinema", R.string.preset_cinema, false, 6, 5, 3, 1, 0, 0, 1, 2, 2, 2),
            new Preset("music", R.string.preset_music, false, 5, 4, 2, 0, -1, 0, 1, 2, 3, 3),
            new Preset("bass", R.string.preset_bass, false, 9, 8, 5, 2, 0, 0, 0, 1, 1, 1),
            new Preset("voice", R.string.preset_voice, false, -2, -2, -1, 0, 1, 3, 4, 3, 1, 0),
            new Preset("night", R.string.preset_night, true, -3, -3, -2, 0, 1, 2, 3, 2, 0, 0),
    };
    static final String[] CUSTOM_IDS = {"my1", "my2"};
    static final int[] CUSTOM_NAMES = {R.string.preset_my1, R.string.preset_my2};

    /** Presets the remote button steps through, unless the owner picked others. */
    static final String DEFAULT_CYCLE = "cinema,bass,my1";

    private static SoundEngine instance;

    static synchronized SoundEngine get(Context ctx) {
        if (instance == null) instance = new SoundEngine(ctx.getApplicationContext());
        return instance;
    }

    final SharedPreferences prefs;
    private DynamicsProcessing dp;
    private String lastEffective = "";
    /** Current output type ("arc", "tv", "bt", ...), from FxService; each has its own preset, curves and room. */
    private volatile String output = "tv";
    /** Media volume as 0..1, for loudness. */
    private volatile float volume = 1f;
    /** A/B: the original sound for a moment. */
    private volatile boolean bypass;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable endBypass = () -> setBypass(false);

    private SoundEngine(Context app) {
        // "fx2": version 1 kept the preset as a number under "fx".
        prefs = app.getSharedPreferences("fx2", Context.MODE_PRIVATE);
    }

    // ---- settings ----

    boolean enabled() { return prefs.getBoolean("enabled", true); }
    String manual() { return prefs.getString(key("preset"), prefs.getString("preset", "cinema")); }
    /** Loudness strength: 0 off, 1 light, 2 medium, 3 strong (most lift around 60 Hz: 4, 7, 10 dB). */
    int loudnessLevel() { return prefs.getInt("loudnessLevel", prefs.getBoolean("loudness", false) ? 1 : 0); }
    boolean loudness() { return loudnessLevel() > 0; }
    boolean bypass() { return bypass; }
    String output() { return output; }
    float volume() { return volume; }

    /** A setting kept per output: soundbar, TV speakers and headphones each remember their own. */
    private String key(String name) { return "p_" + output + "_" + name; }
    boolean leveling() { return prefs.getBoolean("leveling", false); }
    boolean voice() { return prefs.getBoolean("voice", false); }
    boolean punch() { return prefs.getBoolean("punch", false); }
    boolean nightSchedule() { return prefs.getBoolean("nightSchedule", false); }
    int nightFrom() { return prefs.getInt("nightFrom", 22); }
    int nightTo() { return prefs.getInt("nightTo", 7); }

    void setEnabled(boolean on) { prefs.edit().putBoolean("enabled", on).apply(); apply(); }
    void setManual(String id) { prefs.edit().putString(key("preset"), id).apply(); apply(); }
    void setLoudness(boolean on) { setLoudnessLevel(on ? Math.max(1, prefs.getInt("loudnessLast", 1)) : 0); }
    void setLoudnessLevel(int level) {
        level = Math.max(0, Math.min(3, level));
        SharedPreferences.Editor e = prefs.edit().putInt("loudnessLevel", level).remove("loudness");
        if (level > 0) e.putInt("loudnessLast", level);
        e.apply();
        apply();
    }
    /** Light, medium, strong, light ...; turns loudness on when it was off. */
    int nextLoudnessLevel() { int n = loudnessLevel() % 3 + 1; setLoudnessLevel(n); return n; }

    /** A/B compare: the untouched sound, back to the effect by itself after 15 s if nobody lets go. */
    void setBypass(boolean on) {
        bypass = on;
        main.removeCallbacks(endBypass);
        if (on) main.postDelayed(endBypass, 15_000);
        apply();
    }

    void setOutput(String type) {
        if (type == null || type.equals(output)) return;
        output = type;
        Log.i(TAG, "output " + type);
        apply();
    }

    /** Version 4 kept one preset, curves and room for everything; they were measured on the soundbar. */
    void migrateLegacy() {
        if (prefs.getBoolean("migrated5", false)) return;
        SharedPreferences.Editor e = prefs.edit();
        for (String k : new String[]{"preset", "g_my1", "g_my2", "room"}) {
            String v = prefs.getString(k, null);
            if (v != null) { e.putString("p_arc_" + k, v); e.remove(k); }
        }
        if (prefs.contains("roomOn")) { e.putBoolean("p_arc_roomOn", prefs.getBoolean("roomOn", false)); e.remove("roomOn"); }
        e.putBoolean("migrated5", true).apply();
    }

    void setVolume(float v) {
        v = Math.max(0f, Math.min(1f, v));
        if (Math.abs(v - volume) < 0.01f) return;
        volume = v;
        if (loudness()) apply();
    }
    void setLeveling(boolean on) { prefs.edit().putBoolean("leveling", on).apply(); apply(); }
    void setVoice(boolean on) { prefs.edit().putBoolean("voice", on).apply(); apply(); }
    void setPunch(boolean on) { prefs.edit().putBoolean("punch", on).apply(); apply(); }
    void setNightSchedule(boolean on) { prefs.edit().putBoolean("nightSchedule", on).apply(); apply(); }
    void setNightHours(int from, int to) {
        prefs.edit().putInt("nightFrom", clampHour(from)).putInt("nightTo", clampHour(to)).apply();
        apply();
    }

    /** The presets under the remote button, in display order. */
    java.util.List<String> cycleSet() {
        java.util.List<String> chosen = java.util.Arrays.asList(prefs.getString("cycle", DEFAULT_CYCLE).split(","));
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String id : allIds()) if (chosen.contains(id)) out.add(id);
        return out;
    }

    boolean inCycle(String id) { return cycleSet().contains(id); }

    /** Adds or removes a preset from the remote button's list; the last one cannot be removed. */
    void setInCycle(String id, boolean in) {
        java.util.List<String> set = new java.util.ArrayList<>(cycleSet());
        if (in && !set.contains(id)) set.add(id);
        if (!in && set.size() > 1) set.remove(id);
        prefs.edit().putString("cycle", android.text.TextUtils.join(",", set)).apply();
    }

    /** All presets in display order, the two custom slots last. */
    static String[] allIds() {
        String[] ids = new String[BUILT_IN.length + CUSTOM_IDS.length];
        for (int i = 0; i < BUILT_IN.length; i++) ids[i] = BUILT_IN[i].id;
        System.arraycopy(CUSTOM_IDS, 0, ids, BUILT_IN.length, CUSTOM_IDS.length);
        return ids;
    }

    static String name(Context ctx, String id) {
        for (Preset p : BUILT_IN) if (p.id.equals(id)) return ctx.getString(p.name);
        for (int i = 0; i < CUSTOM_IDS.length; i++) if (CUSTOM_IDS[i].equals(id)) return ctx.getString(CUSTOM_NAMES[i]);
        return id;
    }

    static boolean isCustom(String id) {
        for (String c : CUSTOM_IDS) if (c.equals(id)) return true;
        return false;
    }

    int[] gains(String id) {
        for (Preset p : BUILT_IN) if (p.id.equals(id)) return p.gains.clone();
        int[] g = new int[BANDS];
        String saved = prefs.getString(key("g_" + id), prefs.getString("g_" + id, null));
        if (saved == null) return BUILT_IN[1].gains.clone();
        String[] parts = saved.split(",");
        for (int i = 0; i < BANDS && i < parts.length; i++) {
            try { g[i] = Integer.parseInt(parts[i].trim()); } catch (NumberFormatException ignored) { }
        }
        return g;
    }

    /**
     * One band changed by hand. On a built-in preset the curve is copied to "Mój 1" first, so the built-ins stay as
     * they are; on a custom slot that slot is edited. Returns the preset id now picked.
     */
    String setBand(int band, int gain) {
        String id = effective()[0];
        int[] g = gains(id);
        if (!isCustom(id)) id = CUSTOM_IDS[0];
        g[band] = Math.max(MIN_DB, Math.min(MAX_DB, gain));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < BANDS; i++) { if (i > 0) sb.append(','); sb.append(g[i]); }
        prefs.edit().putString(key("g_" + id), sb.toString()).putString(key("preset"), id).apply();
        apply();
        return id;
    }

    /** The next preset on the remote button's list; turns the effect on if it was off. */
    String cycle() {
        java.util.List<String> ids = cycleSet();
        int i = ids.indexOf(manual());
        String next = ids.get((i + 1) % ids.size());
        prefs.edit().putString(key("preset"), next).putBoolean("enabled", true).apply();
        apply();
        return next;
    }

    // ---- room correction ----

    boolean roomOn() { return prefs.getBoolean(key("roomOn"), false) && hasRoom(); }
    boolean hasRoom() { return prefs.contains(key("room")); }

    float[] room() {
        float[] g = new float[ROOM_BANDS];
        String saved = prefs.getString(key("room"), null);
        if (saved == null) return g;
        String[] parts = saved.split(",");
        for (int i = 0; i < ROOM_BANDS && i < parts.length; i++) {
            try { g[i] = Math.max(-15f, Math.min(6f, Float.parseFloat(parts[i]))); } catch (NumberFormatException ignored) { }
        }
        return g;
    }

    void setRoom(float[] g) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ROOM_BANDS; i++) { if (i > 0) sb.append(','); sb.append(Math.round(g[i] * 10) / 10f); }
        prefs.edit().putString(key("room"), sb.toString()).putBoolean(key("roomOn"), true).apply();
        apply();
    }

    void setRoomOn(boolean on) { prefs.edit().putBoolean(key("roomOn"), on).apply(); apply(); }

    void setMeasuring(boolean on) { measuring = on; apply(); }

    // ---- what plays now ----

    boolean nightNow() {
        if (!nightSchedule()) return false;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY), from = nightFrom(), to = nightTo();
        return from == to || (from < to ? h >= from && h < to : h >= from || h < to);
    }

    /** The preset id in effect, and why: "night" or "manual". */
    String[] effective() {
        if (nightNow()) return new String[]{"night", "night"};
        return new String[]{manual(), "manual"};
    }

    boolean active() { return dp != null && enabled(); }

    /** Puts the settings in effect on the output mix, or takes the effect off. Safe to call often. */
    synchronized void apply() {
        if (!enabled() || measuring || bypass) { release(); lastEffective = ""; return; }
        String id = effective()[0];
        boolean night = "night".equals(id);
        // Two layers. Before the compressor: loudness, clear voice and bass punch, the shaping the compressor is
        // meant to react to. After it: the owner's curve and the room correction, so a band the owner lifts is heard
        // in full with every effect on instead of being squeezed back by the compressor.
        float[] g = new float[BANDS];
        if (loudness()) {
            // Ears hear less bass and treble when it is quiet: lift them more the lower the volume.
            // Peak lift where speakers and soundbars still play (60-125 Hz), not at 31 Hz that small subs cannot.
            // On HDMI ARC and optical the amplifier owns the volume, so the TV's own index says little: full amount.
            float max = new float[]{0f, 4f, 7f, 10f}[loudnessLevel()];
            boolean external = "arc".equals(output) || "spdif".equals(output);
            float amt = external ? max : max * (1 - volume);
            float[] shape = {0.5f, 1f, 0.8f, 0.35f, 0, 0, 0, 0.25f, 0.5f, 0.6f};
            for (int i = 0; i < BANDS; i++) g[i] += amt * shape[i];
        }
        // Clear voice and bass punch also shape the curve, so they are heard on loud, finished music too, where a
        // compressor alone changes little.
        if (voice()) {
            float[] v = {0, 0, -1, -2, -1, 1, 3.5f, 3, 1, 0};
            for (int i = 0; i < BANDS; i++) g[i] += v[i];
        }
        if (punch()) {
            float[] pb = {2, 5, 4, 1, -1, 0, 0, 0, 0, 0};
            for (int i = 0; i < BANDS; i++) g[i] += pb[i];
        }
        for (int i = 0; i < BANDS; i++) g[i] = Math.max(MIN_DB, Math.min(MAX_DB, g[i]));
        float[] user = postCurve(gains(id));
        boolean level = leveling() || night;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                if (dp == null || !dp.hasControl()) create();
                DynamicsProcessing.Eq eq = new DynamicsProcessing.Eq(true, true, BANDS);
                float preMax = 0;
                for (int i = 0; i < BANDS; i++) {
                    eq.setBand(i, new DynamicsProcessing.EqBand(true, EDGES[i], g[i]));
                    preMax = Math.max(preMax, g[i]);
                }
                dp.setPreEqAllChannelsTo(eq);
                boolean roomOn = roomOn();
                float[] r = room();
                DynamicsProcessing.Eq post = new DynamicsProcessing.Eq(true, true, ROOM_BANDS);
                float postMax = 0;
                for (int i = 0; i < ROOM_BANDS; i++) {
                    float v = Math.max(MIN_DB, Math.min(MAX_DB, user[i] + (roomOn ? r[i] : 0f)));
                    post.setBand(i, new DynamicsProcessing.EqBand(true, ROOM_EDGES[i], v));
                    postMax = Math.max(postMax, v);
                }
                dp.setPostEqAllChannelsTo(post);
                float max = preMax + postMax;
                dp.setMbcAllChannelsTo(mbc(level, night, voice(), punch()));
                // Some headroom for the boost; the limiter catches the rest. Taking the whole boost back made every
                // lift sound mostly like "quieter".
                dp.setInputGainAllChannelsTo(-0.35f * max);
                dp.setLimiterAllChannelsTo(night
                        ? new DynamicsProcessing.Limiter(true, true, 0, 5f, 200f, 8f, -8f, 0f)
                        : new DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -1f, 0f));
                if (!id.equals(lastEffective)) Log.i(TAG, "now " + id + " (" + effective()[1] + ")");
                lastEffective = id;
                return;
            } catch (RuntimeException e) {
                Log.w(TAG, "effect lost, recreating", e);
                release();
            }
        }
    }

    /** The owner's 10-band curve spread over the 31 third-octave bands of the post-EQ, smooth in log frequency. */
    private static float[] postCurve(int[] g) {
        float[] out = new float[ROOM_BANDS];
        for (int i = 0; i < ROOM_BANDS; i++) {
            // Band k is centred on 31.25 * 2^k Hz.
            double x = Math.log(ROOM_CENTRES[i] / 31.25) / Math.log(2);
            if (x <= 0) { out[i] = g[0]; continue; }
            if (x >= BANDS - 1) { out[i] = g[BANDS - 1]; continue; }
            int k = (int) Math.floor(x);
            double t = x - k;
            out[i] = (float) (g[k] * (1 - t) + g[k + 1] * t);
        }
        return out;
    }

    /**
     * The compressor, four bands: bass to 120 Hz, low mids, the voice range 1-4 kHz, highs.
     * Levelling squeezes every band a little and adds make-up gain; night squeezes harder.
     * Clear voice lifts quiet dialogue in the voice band and leaves loud speech alone.
     * Bass punch lets the attack of a kick or an explosion through and holds the boom after it, so bass hits harder
     * instead of droning.
     */
    private static DynamicsProcessing.Mbc mbc(boolean level, boolean night, boolean voice, boolean punch) {
        float[] edges = {120f, 1000f, 4000f, 20000f};
        boolean any = level || night || voice || punch;
        DynamicsProcessing.Mbc m = new DynamicsProcessing.Mbc(true, any, edges.length);
        for (int i = 0; i < edges.length; i++) {
            // attack ms, release ms, ratio, threshold dB, post gain dB
            float att = 15, rel = 250, ratio = 1, thr = 0, post = 0;
            boolean on = false;
            if (level || night) {
                on = true;
                att = night ? 5 : 15; rel = night ? 150 : 250; ratio = night ? 4 : 2.5f; thr = night ? -32 : -26;
                post = night ? 9 : 5;
            }
            if (i == 0 && punch) {
                on = true;
                // Gentle: a hard squeeze took back as much as the curve added (measured: about 0 dB).
                att = 30; rel = 60; ratio = 2f; thr = -18; post = Math.max(post, 2);
            }
            if (i == 2 && voice) {
                on = true;
                att = 4; rel = 120; ratio = Math.max(ratio, 3); thr = Math.min(thr, -34); post = Math.max(post, 7);
            }
            m.setBand(i, new DynamicsProcessing.MbcBand(on, edges[i], att, rel, ratio, thr, 6f, -90f, 1f, 0f, post));
        }
        return m;
    }

    private void create() {
        release();
        DynamicsProcessing.Config cfg = new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                true, BANDS, true, 4, true, ROOM_BANDS, true).build();
        dp = new DynamicsProcessing(1000, 0, cfg);
        dp.setEnabled(true);
        Log.i(TAG, "effect attached to the output mix");
    }

    synchronized void release() {
        if (dp == null) return;
        try {
            dp.setEnabled(false);
            dp.release();
        } catch (RuntimeException ignored) {
        }
        dp = null;
    }

    private static int clampHour(int h) { return ((h % 24) + 24) % 24; }
}
