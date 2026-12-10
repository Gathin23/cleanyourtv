package com.gathin.overhead;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which runway one aerodrome is using, guessed from the traffic: the runway_info line under the plane count. It is a
 * guess from what the aircraft do near the runway ends, not ATC information.
 *
 * <ul>
 *   <li>Landing on an end: airborne below 4000 ft, descending at 300 ft/min or more, flying the runway's direction
 *       (within 15 deg), within 400 m of its extended centreline, from 8 km before that end to the runway's middle.
 *   <li>Taking off: the same, but climbing at 300 ft/min or more, from the runway's middle to 8 km past its far end;
 *       or rolling along the runway itself (within 100 m of it) at 40 kt or more and at least 5 kt faster than this
 *       aircraft's previous fix, so a landing that slows down on the runway does not count.
 * </ul>
 *
 * Only fresh positions count (adsb.fi repeats a last position for a while). The latest evidence per mode is kept;
 * evidence for the opposite direction clears the other mode, as the airport has turned round.
 *
 * <p>Designators come from the map's runway ref ("13L/31R"); without one, from the true bearing (magnetic
 * variation is not known here, so one can be a number off where it is large), with L, C and R from the side-by-side
 * order of parallel runways.
 *
 * <p>Threads: made on the map thread, then {@link #observe} and the getters run on the render thread only. Nothing
 * is allocated per poll: the take-off roll memory is fixed arrays.
 */
final class RunwayUse {
    /** A runway belongs to the aerodrome whose label point is this close. */
    static final double NEAR_M = 4000;
    /** How far before the threshold (landing) or past the far end (take-off) an aircraft still counts. */
    static final double FINAL_M = 8000;
    static final double LATERAL_M = 400, ROLL_LATERAL_M = 100;
    static final double ALIGN_DEG = 15;
    static final double MAX_ALT_FT = 4000, MIN_VR_FPM = 300;
    static final double ROLL_KT = 40, ROLL_GAIN_KT = 5, ROLL_PRIOR_S = 30;
    /** A position older than this in the answer is a repeat, not a new fix. */
    static final double FRESH_S = 10;
    /** After this long the line says how old its evidence is. */
    static final double AGO_S = 600;
    private static final int MEMORY = 32;
    static final int LANDING = 0, TAKEOFF = 1;

    /** The code shown: IATA, else ICAO. */
    final String code;
    /** The aerodrome's ICAO code, "" when the map has none. */
    final String icao;
    /** How long an aircraft's own landing or take-off is remembered for its card. */
    static final double SIGN_S = 900;
    private static final int SIGNS = 64;

    /** One aircraft's last sign: LANDING or TAKEOFF, on which end, when (mono s). */
    static final class Sign {
        final int mode;
        final String designator;
        final double at;

        Sign(int mode, String designator, double at) {
            this.mode = mode;
            this.designator = designator;
            this.at = at;
        }
    }

    /** Per aircraft (hex), written by the poll thread and read by the render thread: guarded by itself. */
    private final Map<String, Sign> signs = new LinkedHashMap<String, Sign>(16, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Sign> eldest) {
            return size() > SIGNS;
        }
    };
    private final double mpp;
    private final float ax, ay;
    private final float reachPx;
    // One entry per runway end, in the direction of travel when using it: threshold, unit vector, length, bearing.
    private final int ends;
    private final String[] des;
    private final float[] tx, ty, ux, uy, len;
    private final double[] brg;

    // The take-off roll needs this aircraft's previous fix: the last few near the aerodrome, round.
    private final String[] memHex = new String[MEMORY];
    private final float[] memX = new float[MEMORY], memY = new float[MEMORY], memGs = new float[MEMORY];
    private final double[] memT = new double[MEMORY];
    private int memNext;

    private final String[] mode = new String[2];
    private final double[] modeAt = {Double.NaN, Double.NaN};
    private final double[] modeBrg = new double[2];
    private final int[] modeEnd = {-1, -1};
    private int version;

    private RunwayUse(String code, Label at, List<Runway> runways, double mpp) {
        this.code = code;
        this.icao = at.icao;
        this.mpp = mpp;
        this.ax = at.x;
        this.ay = at.y;
        this.reachPx = (float) ((NEAR_M + FINAL_M + 2000) / mpp);
        ends = runways.size() * 2;
        des = new String[ends];
        tx = new float[ends];
        ty = new float[ends];
        ux = new float[ends];
        uy = new float[ends];
        len = new float[ends];
        brg = new double[ends];
        for (int i = 0; i < runways.size(); i++) {
            Runway r = runways.get(i);
            String[] d = designators(r, runways);
            end(2 * i, r.x0, r.y0, r.x1, r.y1, d[0]);
            end(2 * i + 1, r.x1, r.y1, r.x0, r.y0, d[1]);
        }
    }

    private void end(int i, float x0, float y0, float x1, float y1, String d) {
        float l = (float) Math.hypot(x1 - x0, y1 - y0);
        des[i] = d;
        tx[i] = x0;
        ty[i] = y0;
        ux[i] = (x1 - x0) / l;
        uy[i] = (y1 - y0) / l;
        len[i] = l;
        brg[i] = bearing(x0, y0, x1, y1);
    }

    /**
     * The aerodrome the setting names (an IATA or ICAO code, any case), or with "auto" (or null, or empty) the one
     * nearest the centre of the frame that has runways in the map; null when there is none.
     */
    static RunwayUse create(MapData map, Frame f, String airport) {
        if (map == null) return null;
        boolean auto = airport == null || airport.isEmpty() || "auto".equalsIgnoreCase(airport);
        List<Label> list = new ArrayList<>();
        for (Label l : map.labels) {
            if (!l.aerodrome()) continue;
            if (auto || airport.equalsIgnoreCase(l.name) || airport.equalsIgnoreCase(l.icao)) list.add(l);
        }
        float cx = f.w / 2f, cy = f.h / 2f;
        list.sort((a, b) -> Double.compare(Math.hypot(a.x - cx, a.y - cy), Math.hypot(b.x - cx, b.y - cy)));
        for (Label l : list) {
            List<Runway> own = new ArrayList<>();
            double near = NEAR_M / f.mpp;
            for (Runway r : map.runways) {
                if (r.length() * f.mpp >= 100 && segmentDistance(l.x, l.y, r) <= near) own.add(r);
            }
            if (own.isEmpty()) continue;
            String code = "airport".equals(l.kind) || l.icao.isEmpty() ? l.name : l.icao;
            return new RunwayUse(code, l, own, f.mpp);
        }
        return null;
    }

    /** One aircraft in a poll, with x and y already in screen px; pollNow is the answer's clock, mono ours. */
    void observe(Sample s, double pollNow, double mono) {
        if (pollNow - s.posTime > FRESH_S) return;
        if (Math.abs(s.x - ax) > reachPx || Math.abs(s.y - ay) > reachPx) return;
        int prior = -1;
        for (int i = 0; i < MEMORY; i++) {
            if (memHex[i] != null && memHex[i].equals(s.hex)) {
                prior = i;
                break;
            }
        }
        double heading = s.trackDeg;
        boolean priorOk = prior >= 0 && s.posTime - memT[prior] > 0.5 && s.posTime - memT[prior] <= ROLL_PRIOR_S;
        if (Double.isNaN(heading) && priorOk) {
            double dx = s.x - memX[prior], dy = s.y - memY[prior];
            if (Math.hypot(dx, dy) * mpp >= 50) heading = bearing(memX[prior], memY[prior], s.x, s.y);
        }
        if (!Double.isNaN(heading)) {
            boolean airborne = !s.ground && !Double.isNaN(s.altFt);
            boolean low = airborne && s.altFt < MAX_ALT_FT;
            boolean rolling = priorOk && s.gsKt >= ROLL_KT && s.gsKt - memGs[prior] >= ROLL_GAIN_KT;
            int bestLand = -1, bestOff = -1;
            double landSide = Double.MAX_VALUE, offSide = Double.MAX_VALUE;
            for (int i = 0; i < ends; i++) {
                if (Math.abs(Traffic.wrap180(heading - brg[i])) > ALIGN_DEG) continue;
                double rx = s.x - tx[i], ry = s.y - ty[i];
                double along = (rx * ux[i] + ry * uy[i]) * mpp, side = Math.abs(rx * uy[i] - ry * ux[i]) * mpp;
                double l = len[i] * mpp;
                if (side > LATERAL_M) continue;
                if (low && s.vrFpm <= -MIN_VR_FPM && along >= -FINAL_M && along <= l / 2) {
                    if (side < landSide) {
                        landSide = side;
                        bestLand = i;
                    }
                } else if ((low && s.vrFpm >= MIN_VR_FPM && along >= l / 2 && along <= l + FINAL_M)
                        || (rolling && side <= ROLL_LATERAL_M && along >= 0 && along <= l)) {
                    if (side < offSide) {
                        offSide = side;
                        bestOff = i;
                    }
                }
            }
            if (bestLand >= 0) {
                record(LANDING, bestLand, mono);
                sign(s.hex, new Sign(LANDING, des[bestLand], mono));
            }
            if (bestOff >= 0) {
                record(TAKEOFF, bestOff, mono);
                sign(s.hex, new Sign(TAKEOFF, des[bestOff], mono));
            }
        }
        int m = prior >= 0 ? prior : memNext;
        if (prior < 0) memNext = (memNext + 1) % MEMORY;
        memHex[m] = s.hex;
        memX[m] = s.x;
        memY[m] = s.y;
        memGs[m] = Double.isNaN(s.gsKt) ? Float.MAX_VALUE : (float) s.gsKt;   // unknown: no gain from it
        memT[m] = s.posTime;
    }

    private void record(int m, int end, double mono) {
        int other = 1 - m;
        if (modeEnd[m] != end) version++;
        mode[m] = des[end];
        modeEnd[m] = end;
        modeAt[m] = mono;
        modeBrg[m] = brg[end];
        // The other way round now: what the other mode last showed is out of date.
        if (mode[other] != null && Math.abs(Traffic.wrap180(modeBrg[other] - brg[end])) > 90) {
            mode[other] = null;
            modeEnd[other] = -1;
            modeAt[other] = Double.NaN;
            version++;
        }
    }

    private void sign(String hex, Sign sg) {
        if (hex == null) return;
        synchronized (signs) {
            signs.put(hex, sg);
        }
    }

    /** This aircraft's own landing or take-off here within SIGN_S, or null. Any thread. */
    Sign sign(String hex, double mono) {
        if (hex == null) return null;
        Sign sg;
        synchronized (signs) {
            sg = signs.get(hex);
        }
        return sg != null && mono - sg.at <= SIGN_S ? sg : null;
    }

    /** Whether a route's airport code (IATA or ICAO, any case) is this aerodrome. */
    boolean is(String airportCode) {
        return airportCode != null && !airportCode.isEmpty()
                && (airportCode.equalsIgnoreCase(code) || airportCode.equalsIgnoreCase(icao));
    }

    /** The designator last seen for LANDING or TAKEOFF, or null. */
    String designator(int m) {
        return mode[m];
    }

    /** Changes whenever a shown designator does. */
    int version() {
        return version;
    }

    /** Our clock (mono s) of the newest evidence, NaN when there is none. */
    double lastAt() {
        double a = modeAt[0], b = modeAt[1];
        return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.max(a, b);
    }

    /** Whole minutes since the newest evidence when that is over AGO_S, else 0 (not shown). */
    int agoMinutes(double mono) {
        double t = lastAt();
        if (Double.isNaN(t) || mono - t < AGO_S) return 0;
        return (int) ((mono - t) / 60);
    }

    /**
     * The line: "BUD · landing 31R · taking off 31L", "BUD · runway 31" when both use one end, plus " · 12 min ago"
     * after AGO_S. Words come from the resources; ago is the minutes template split round its number. False (and b
     * empty) when nothing was seen yet.
     */
    boolean text(CharBuf b, String landing, String takingOff, String runway, String[] ago, double mono) {
        b.clear();
        String l = mode[LANDING], t = mode[TAKEOFF];
        if (l == null && t == null) return false;
        b.append(code);
        if (l != null && l.equals(t)) {
            b.append(" · ").append(runway).append(' ').append(l);
        } else {
            if (l != null) b.append(" · ").append(landing).append(' ').append(l);
            if (t != null) b.append(" · ").append(takingOff).append(' ').append(t);
        }
        int min = agoMinutes(mono);
        if (min > 0) b.append(" · ").append(ago[0]).append(min, (char) 0).append(ago[1]);
        return true;
    }

    // ---------- designators ----------

    /** Bearing in degrees (0 north, clockwise) from one screen point to another: screen y grows downwards. */
    static double bearing(double x0, double y0, double x1, double y1) {
        return (Math.toDegrees(Math.atan2(x1 - x0, -(y1 - y0))) + 360) % 360;
    }

    /**
     * The designators of r's two ends: [0] for landing from (x0, y0) towards (x1, y1), [1] the other way. From the
     * map's ref when it has one ("13L/31R", "LHBP 13L-31R", "09"), else from the bearing, with L, C or R from the
     * order of the parallel runways in all (r among them) as seen in that direction.
     */
    static String[] designators(Runway r, List<Runway> all) {
        double b = bearing(r.x0, r.y0, r.x1, r.y1), back = (b + 180) % 360;
        String[] t = refTokens(r.ref);
        if (t[0] != null && t[1] != null && Math.abs(number(t[0]) - number(t[1])) == 18) {
            return off(number(t[0]) * 10, b) <= off(number(t[1]) * 10, b) ? new String[] {t[0], t[1]}
                    : new String[] {t[1], t[0]};
        }
        if (t[0] != null && t[1] == null) {
            String other = reciprocal(t[0]);
            return off(number(t[0]) * 10, b) <= off(number(t[0]) * 10, back) ? new String[] {t[0], other}
                    : new String[] {other, t[0]};
        }
        return new String[] {derived(r, b, all), derived(r, back, all)};
    }

    /** The number for a bearing and the side letter among parallels. */
    private static String derived(Runway r, double b, List<Runway> all) {
        int n = (int) Math.round(b / 10) % 36;
        if (n == 0) n = 36;
        String num = (n < 10 ? "0" : "") + n;
        // Left of the direction of travel, in screen coordinates (y down): (-cos b, -sin b).
        double lx = -Math.cos(Math.toRadians(b)), ly = -Math.sin(Math.toRadians(b));
        double mine = ((r.x0 + r.x1) / 2.0) * lx + ((r.y0 + r.y1) / 2.0) * ly;
        int parallels = 0, leftOfMe = 0;
        for (Runway o : all) {
            double ob = bearing(o.x0, o.y0, o.x1, o.y1);
            double d = Math.abs(Traffic.wrap180(ob - b));
            if (Math.min(d, 180 - d) > 10) continue;
            parallels++;
            if (o != r && ((o.x0 + o.x1) / 2.0) * lx + ((o.y0 + o.y1) / 2.0) * ly > mine) leftOfMe++;
        }
        if (parallels == 2) return num + (leftOfMe == 0 ? "L" : "R");
        if (parallels == 3) return num + (leftOfMe == 0 ? "L" : leftOfMe == 1 ? "C" : "R");
        return num;
    }

    /** Up to two designators in a ref, normalised to two digits ("9" is "09"); [i] null when missing. */
    static String[] refTokens(String ref) {
        String[] out = new String[2];
        int found = 0, i = 0, n = ref == null ? 0 : ref.length();
        while (i < n && found < 2) {
            int start = i;
            while (i < n && Character.isLetterOrDigit(ref.charAt(i))) i++;
            if (i > start) {
                String tok = token(ref.substring(start, i));
                if (tok != null) out[found++] = tok;
            } else {
                i++;
            }
        }
        return out;
    }

    private static String token(String s) {
        int d = 0;
        while (d < s.length() && s.charAt(d) >= '0' && s.charAt(d) <= '9') d++;
        if (d < 1 || d > 2 || s.length() - d > 1) return null;
        int num = Integer.parseInt(s.substring(0, d));
        if (num < 1 || num > 36) return null;
        String side = s.substring(d).toUpperCase(java.util.Locale.ROOT);
        if (!side.isEmpty() && !"L".equals(side) && !"C".equals(side) && !"R".equals(side)) return null;
        return (num < 10 ? "0" : "") + num + side;
    }

    private static int number(String des) {
        return Integer.parseInt(des.substring(0, 2));
    }

    /** "13L" to "31R": the other end of the same runway. */
    static String reciprocal(String des) {
        int n = (number(des) + 18 - 1) % 36 + 1;
        String side = des.substring(2);
        if ("L".equals(side)) side = "R";
        else if ("R".equals(side)) side = "L";
        return (n < 10 ? "0" : "") + n + side;
    }

    private static double off(double a, double b) {
        return Math.abs(Traffic.wrap180(a - b));
    }

    /** Distance in px from (px, py) to the runway's centreline segment. */
    private static double segmentDistance(float px, float py, Runway r) {
        double dx = r.x1 - r.x0, dy = r.y1 - r.y0, l2 = dx * dx + dy * dy;
        double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - r.x0) * dx + (py - r.y0) * dy) / l2));
        return Math.hypot(px - (r.x0 + t * dx), py - (r.y0 + t * dy));
    }
}
