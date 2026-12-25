package com.gathin.overhead;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The motion model, ported 1:1 from the approved mockup (ingest/step/update). Polls arrive every few seconds;
 * between them each aircraft flies on from its last fix with its reported speed and track, plus the
 * acceleration and turn rate seen between fixes, which fade out (DECAY_S) so a turn doesn't go on for ever. A
 * new fix replaces the state, and the difference to what was on screen is kept as a correction that decays in
 * about a second (ERR_S), so planes never jump.
 *
 * <p>Threads: {@link #ingest} is called on the poll thread and only queues the poll. Everything else (and the
 * real work of a poll) runs on the render thread in {@link #update}, so the tracks need no locks.
 *
 * <p>Pixel constants are the mockup's at 1080 lines and scale with the screen height.
 */
final class Traffic {
    static final double DECAY_S = 15, ERR_S = 0.9, MAX_A = 5, MAX_W = 4;
    static final double KT = 0.514444;
    static final double DEAD_BAND = 0.15, STEP_S = 0.25;
    static final double FADE_IN_S = 1.5, FADE_OUT_S = 2, TRAIL_S = 0.5;
    /** Trails other than the short one skip a point closer than this (mockup px) to the last one. */
    static final double TRAIL_STEP = 2;
    static final int MISSED_POLLS = 2;
    static final double FEATURE_S = 10;
    /** A fix older than this is flown forward from this far back only (a stale answer, not worth 1000 steps). */
    private static final double MAX_EXTRAPOLATE_S = 120;
    /** A provider clock that moves against ours by more than this is taken as a new clock, not as latency. */
    private static final double CLOCK_JUMP_S = 5;
    /** How fast the clock offset may creep up per poll (it follows the lowest latency seen; see apply()). */
    private static final double OFFSET_CREEP_S = 0.02;
    private static final int MAX_QUEUED = 4;

    private static final class Arrival {
        final Poll poll;
        final double mono;

        Arrival(Poll poll, double mono) {
            this.poll = poll;
            this.mono = mono;
        }
    }

    private final Frame f;
    private final double px; // screen px per mockup px
    /** The trail every new track gets a fresh copy of (the trail setting, in this frame's px). */
    private final Trail trailKind;
    private final ConcurrentLinkedQueue<Arrival> pending = new ConcurrentLinkedQueue<>();
    private final Map<String, Track> byHex = new HashMap<>();
    private final ArrayList<Track> list = new ArrayList<>();
    private final List<Track> view = Collections.unmodifiableList(list);
    private List<Sample> ground = Collections.emptyList();
    private final Set<String> seen = new HashSet<>();
    private final float[] xy = new float[2];
    private double offset = Double.NaN;
    private int applied;
    /** The runway line's guesser, set (once the map is in) on the map thread; null when runway_info is off. */
    private volatile RunwayUse runways;

    // The card: newcomers (not in the first poll) first, otherwise the next one by hex every FEATURE_S.
    private final List<String> fresh = new ArrayList<>();
    private final ArrayList<Track> cand = new ArrayList<>();
    private String featured;
    private double featuredUntil;

    Traffic(Frame f) {
        this(f, Config.TRAILS[0]);
    }

    /** trail: a settings.txt trail value (short, 30s ... 300s, 2km ... 40km, full). */
    Traffic(Frame f, String trail) {
        this.f = f;
        this.px = f.h / 1080.0;
        this.trailKind = Trail.forSetting(trail, f.mpp, (float) (TRAIL_STEP * px));
    }

    /** Poll thread: hand the poll to the render thread. mono = monotonic seconds when it arrived. */
    void ingest(Poll p, double mono) {
        pending.add(new Arrival(p, mono));
        // The render thread is paused (screen off): keep only the latest few, they replace each other anyway.
        while (pending.size() > MAX_QUEUED) pending.poll();
    }

    /** Render thread, once per frame: apply any new poll, then fly every track on by dt. */
    void update(double dt, double mono) {
        for (Arrival a; (a = pending.poll()) != null; ) apply(a.poll, a.mono, mono);
        double e = Math.exp(-dt / ERR_S);
        double out = 60 * px;
        for (Iterator<Track> it = list.iterator(); it.hasNext(); ) {
            Track tr = it.next();
            step(tr, dt, mono - tr.ts);
            tr.ex *= e;
            tr.ey *= e;
            tr.ealt *= e;
            tr.x = (float) (tr.sx + tr.ex);
            tr.y = (float) (tr.sy + tr.ey);
            tr.alt = tr.salt + tr.ealt;
            boolean outside = tr.x < -out || tr.x > f.w + out || tr.y < -out || tr.y > f.h + out;
            boolean leaving = tr.gone || outside;
            tr.alpha = (float) clamp(tr.alpha + (leaving ? -dt / FADE_OUT_S : dt / FADE_IN_S), 0, 1);
            if (leaving && tr.alpha == 0) {
                it.remove();
                byHex.remove(tr.hex);
                continue;
            }
            tr.trailT += dt;
            if (tr.trailT >= TRAIL_S) {
                tr.trailT = 0;
                tr.trail.add(tr.x, tr.y, mono);
            }
        }
    }

    /** Airborne tracks, including those fading in or out. A live view: read it on the render thread only. */
    List<Track> tracks() {
        return view;
    }

    /** Aircraft on the ground within the screen, from the latest poll, with x/y set. */
    List<Sample> ground() {
        return ground;
    }

    void setRunways(RunwayUse r) {
        runways = r;
    }

    /** The runway line's guesser, or null (off, no map yet, or no aerodrome with runways). Render thread. */
    RunwayUse runways() {
        return runways;
    }

    Track track(String hex) {
        return hex == null ? null : byHex.get(hex);
    }

    /** "N planes in the air": the tracks that have not gone. */
    int airborne() {
        int n = 0;
        for (Track t : list) if (!t.gone) n++;
        return n;
    }

    /**
     * The hex of the aircraft on the card, or null. It changes every FEATURE_S (or when it leaves); an aircraft
     * that entered the area after the first poll goes first, then the next visible one in hex order.
     */
    String featured(double mono) {
        if (featured != null && byHex.containsKey(featured) && mono < featuredUntil) return featured;
        // Only the plane itself has to be on the screen: a wider margin kept a plane coming in from the edge off
        // the card for a couple of turns while the others took theirs.
        double edge = 40 * px;
        cand.clear();
        for (Track t : list) {
            if (t.alpha > 0.9f && !t.gone && t.x > edge && t.x < f.w - edge && t.y > edge && t.y < f.h - edge) cand.add(t);
        }
        cand.sort((a, b) -> a.hex.compareTo(b.hex));
        Track next = null;
        // A newcomer that is still on its way in (fading in, or near the edge) keeps its place in the queue;
        // one that has left is dropped.
        for (Iterator<String> it = fresh.iterator(); it.hasNext() && next == null; ) {
            String hex = it.next();
            Track t = byHex.get(hex);
            if (t == null || t.gone) {
                it.remove();
            } else if (cand.contains(t)) {
                next = t;
                it.remove();
            }
        }
        if (next == null && !cand.isEmpty()) {
            next = cand.get(0);
            String after = featured == null ? "" : featured;
            for (Track t : cand) {
                if (t.hex.compareTo(after) > 0) {
                    next = t;
                    break;
                }
            }
        }
        featured = next == null ? null : next.hex;
        featuredUntil = mono + FEATURE_S;
        return featured;
    }

    private void apply(Poll p, double arrival, double now) {
        // Provider clock to ours. The raw offset includes this poll's network latency, which varies; following
        // the lowest one seen keeps fixes from jittering in time (a 0.3 s jitter is 4 px at 20 km). It may creep
        // up slowly, and a real jump (another server, a clock step) is taken at once.
        double raw = arrival - p.now;
        if (Double.isNaN(offset) || Math.abs(raw - offset) > CLOCK_JUMP_S) offset = raw;
        else offset = Math.min(raw, offset + OFFSET_CREEP_S);

        seen.clear();
        RunwayUse rw = runways;
        List<Sample> onGround = new ArrayList<>();
        double gpx = 20 * px;
        for (Sample s : p.aircraft) {
            f.toScreen(s.lat, s.lon, xy);
            s.x = xy[0];
            s.y = xy[1];
            if (rw != null) rw.observe(s, p.now, now);
            if (s.ground || Double.isNaN(s.altFt)) {
                if (s.x > -gpx && s.x < f.w + gpx && s.y > -gpx && s.y < f.h + gpx) onGround.add(s);
                continue;
            }
            seen.add(s.hex);
            Track tr = byHex.get(s.hex);
            boolean prev = tr != null && tr.hasLast;
            double ts = s.posTime + offset;
            double gs = s.gsKt, trk = s.trackDeg;
            // Speed and heading: reported, or worked out from the two positions.
            if ((Double.isNaN(gs) || Double.isNaN(trk)) && prev && ts - tr.lastTs > 0.5) {
                double dx = s.x - tr.lastX, dy = s.y - tr.lastY, dt = ts - tr.lastTs;
                if (Double.isNaN(gs)) gs = Math.hypot(dx, dy) * f.mpp / KT / dt;
                if (Double.isNaN(trk)) trk = (Math.toDegrees(Math.atan2(dx, -dy)) + 360) % 360;
            }
            // Known when reported or measured; a guess (the last value, or 0 kt north on a first fix) must not be
            // compared with the next fix, or it reads as a hard acceleration and turn that take polls to settle.
            boolean known = !Double.isNaN(gs) && !Double.isNaN(trk);
            if (Double.isNaN(gs)) gs = prev ? tr.lastGs : 0;
            if (Double.isNaN(trk)) trk = prev ? tr.lastTrk : 0;
            double acc = 0, w = 0;
            if (prev && known && tr.lastKnown && ts - tr.lastTs >= 1 && ts - tr.lastTs <= 20) {
                double dt = ts - tr.lastTs;
                acc = (gs - tr.lastGs) / dt;
                if (Math.abs(acc) < DEAD_BAND) acc = 0;
                w = !Double.isNaN(s.trackRate) ? s.trackRate : wrap180(trk - tr.lastTrk) / dt;
                if (Math.abs(w) < DEAD_BAND) w = 0;
                acc = clamp(0.5 * acc + 0.5 * tr.a, -MAX_A, MAX_A);
                w = clamp(0.5 * w + 0.5 * tr.w, -MAX_W, MAX_W);
            } else if (!Double.isNaN(s.trackRate)) {
                w = clamp(s.trackRate, -MAX_W, MAX_W);
            }
            boolean created = tr == null;
            if (created) {
                tr = new Track(s.hex, trailKind.fresh());
                byHex.put(s.hex, tr);
                list.add(tr);
                // Outside the screen a track is dropped as soon as it is made, and made again next poll: once.
                if (applied > 0 && !fresh.contains(s.hex)) fresh.add(s.hex);
            }
            // The previous drawn position, before the state is replaced.
            double oldX = tr.x, oldY = tr.y, oldAlt = tr.alt;
            // Fresh state: from the moment of the fix up to now.
            tr.sx = s.x;
            tr.sy = s.y;
            tr.gs = gs;
            tr.trk = trk;
            tr.salt = s.altFt;
            tr.vr = s.vrFpm;
            tr.a = acc;
            tr.w = w;
            double fix = Math.max(ts, now - MAX_EXTRAPOLATE_S);
            for (double t = fix; t < now; ) {
                double d = Math.min(STEP_S, now - t);
                step(tr, d, t - fix);
                t += d;
            }
            if (created) {
                tr.ex = tr.ey = tr.ealt = 0;
                tr.x = (float) tr.sx;
                tr.y = (float) tr.sy;
                tr.alt = tr.salt;
            } else {
                tr.ex = oldX - tr.sx;
                tr.ey = oldY - tr.sy;
                tr.ealt = oldAlt - tr.salt;
                // Too far off to glide: a bad fix earlier, or a long gap. Jump rather than slide across the map.
                if (Math.hypot(tr.ex, tr.ey) > 80 * px) tr.ex = tr.ey = 0;
            }
            tr.ts = fix;
            tr.hasLast = true;
            tr.lastX = s.x;
            tr.lastY = s.y;
            tr.lastTs = ts;
            tr.lastGs = gs;
            tr.lastKnown = known;
            tr.lastTrk = trk;
            tr.miss = 0;
            tr.gone = false;
            tr.callsign = s.callsign;
            tr.reg = s.reg;
            tr.type = s.type;
            tr.desc = s.desc;
            tr.heli |= s.heli;
        }
        for (Track tr : list) {
            if (!seen.contains(tr.hex) && ++tr.miss >= MISSED_POLLS) tr.gone = true;
        }
        ground = onGround;
        applied++;
        if (fresh.size() > 64) fresh.subList(0, fresh.size() - 64).clear();
    }

    /** One integration step; tau = time since the fix, which fades the rates out. */
    private void step(Track st, double dt, double tau) {
        double k = Math.exp(-Math.max(0, tau) / DECAY_S);
        st.gs = Math.max(0, st.gs + st.a * k * dt);
        st.trk = (st.trk + st.w * k * dt + 360) % 360;
        double v = st.gs * KT / f.mpp, r = Math.toRadians(st.trk);
        st.sx += v * Math.sin(r) * dt;
        st.sy -= v * Math.cos(r) * dt;
        st.salt = Math.max(0, st.salt + st.vr / 60 * k * dt);
    }

    static double wrap180(double d) {
        return ((d % 360) + 540) % 360 - 180;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
