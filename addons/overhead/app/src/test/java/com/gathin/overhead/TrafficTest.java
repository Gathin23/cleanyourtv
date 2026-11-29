package com.gathin.overhead;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

/**
 * The motion model against planes with a known true path: polls every 4 s, frames at 30 fps, a test clock.
 * Provider time t is monotonic time t + 50 s; positions are 0.5 s old when polled.
 */
public class TrafficTest {
    private static final Frame F = new Frame(51.4700, -0.4543, 20, 1920, 1080);
    private static final double DT = 1 / 30.0, MONO0 = 50, PROVIDER0 = 1_000_000, SEEN = 0.5;
    private static final double PX_PER_KT = Traffic.KT / F.mpp; // px/s per knot

    /** A true path: {x, y, gsKt, trackDeg} at time t (s). */
    interface Path {
        double[] at(double t);
    }

    private static final class Sim {
        Traffic traffic = new Traffic(F);

        Sim(String trail) {
            traffic = new Traffic(F, trail);
        }

        Sim() {}
        final Map<String, Path> planes = new LinkedHashMap<>();
        final Map<String, Double> joins = new LinkedHashMap<>();
        double mono = MONO0;
        int k;
        boolean sendGs = true, sendTrack = true;
        double trackRate = Double.NaN;
        double hideFrom = Double.MAX_VALUE; // poll time from which "a" is no longer reported
        double shiftFrom = Double.MAX_VALUE, shiftPx; // reported positions off by shiftPx from this poll time
        Random jitter; // network latency 0.1..0.4 s when set

        Sim plane(String hex, Path p) {
            planes.put(hex, p);
            return this;
        }

        Sim joinsAt(String hex, double t, Path p) {
            planes.put(hex, p);
            joins.put(hex, t);
            return this;
        }

        double t() {
            return mono - MONO0;
        }

        /** One frame: maybe a poll arrives, then the model moves on. */
        void frame() {
            mono += DT;
            double pollT = 4.0 * k;
            double latency = jitter == null ? 0 : 0.1 + 0.3 * jitter.nextDouble();
            if (mono >= MONO0 + pollT + latency) {
                traffic.ingest(poll(pollT), MONO0 + pollT + latency);
                k++;
            }
            traffic.update(DT, mono);
        }

        void run(double seconds) {
            for (int i = 0, n = (int) Math.round(seconds / DT); i < n; i++) frame();
        }

        Poll poll(double t) {
            List<Sample> list = new ArrayList<>();
            for (Map.Entry<String, Path> e : planes.entrySet()) {
                String hex = e.getKey();
                if (hex.equals("a") && t >= hideFrom) continue;
                if (joins.containsKey(hex) && t < joins.get(hex)) continue;
                double[] s = e.getValue().at(t - SEEN);
                double x = s[0] + (t >= shiftFrom ? shiftPx : 0);
                double[] ll = MvtWriter.latLon(F, x, s[1]);
                Sample a = new Sample();
                a.hex = hex;
                a.callsign = "TST" + hex.toUpperCase();
                a.lat = ll[0];
                a.lon = ll[1];
                a.altFt = 10000;
                a.gsKt = sendGs ? s[2] : Double.NaN;
                a.trackDeg = sendTrack ? s[3] : Double.NaN;
                a.trackRate = trackRate;
                a.posTime = PROVIDER0 + t - SEEN;
                list.add(a);
            }
            return new Poll(PROVIDER0 + t, list);
        }

        Track track(String hex) {
            return traffic.track(hex);
        }
    }

    private static Path straight(double x0, double y0, double kt) {
        return t -> new double[] {x0 + kt * PX_PER_KT * t, y0, kt, 90};
    }

    private static Path still(double x, double y) {
        return t -> new double[] {x, y, 0, 0};
    }

    private static double error(Track tr, Path p, double t) {
        double[] s = p.at(t);
        return Math.hypot(tr.x - s[0], tr.y - s[1]);
    }

    @Test
    public void trailsFollowTheDrawnPathAsTheSettingSays() {
        // 250 kt is 6.2 px/s here, 3.3 px a point (above the 2 px step); the points are the drawn path, in scene px.
        Path p = straight(100, 540, 250);
        Sim shortSim = new Sim().plane("a", p), timed = new Sim("60s").plane("a", p), full = new Sim("full").plane("a", p);
        for (Sim sim : new Sim[] {shortSim, timed, full}) sim.run(120);
        Trail st = shortSim.track("a").trail, tt = timed.track("a").trail, ft = full.track("a").trail;
        assertEquals(Trail.SHORT, st.kind);
        // A point every 0.5 s of frames: at 30 fps that is every 16th frame (0.53 s).
        assertEquals(180, st.len);                       // as before: the last 180 points
        assertTrue(tt.len >= 110 && tt.len <= 121);      // the last 60 s
        assertTrue(tt.xy[0] >= p.at(60)[0] - 1.5 && tt.xy[0] <= p.at(61)[0] + 1.5);
        assertTrue(st.xy[0] < tt.xy[0]);
        assertTrue(ft.len >= 220);                       // everything since the first fix
        assertEquals(p.at(16 * DT)[0], ft.xy[0], 1.5);           // the first point, 16 frames in
        for (int i = 0; i < ft.len; i++) assertEquals(540, ft.xy[2 * i + 1], 1e-3);
    }

    @Test
    public void constantSpeedStraightLine() {
        Path p = straight(400, 540, 400);
        Sim sim = new Sim().plane("a", p);
        sim.run(2);
        double worst = 0;
        for (int i = 0; i < 30 * 36; i++) {
            sim.frame();
            worst = Math.max(worst, error(sim.track("a"), p, sim.t()));
        }
        // The model is one frame ahead (as the mockup): 400 kt is 0.33 px a frame.
        assertTrue("worst " + worst, worst < 1);
        Track tr = sim.track("a");
        assertEquals(400, tr.gs, 1e-6);
        assertEquals(90, tr.trk, 1e-6);
        assertEquals(0, tr.a, 0);
        assertEquals(0, tr.w, 0);
        assertEquals(1, tr.alpha, 0);
        assertEquals("TSTA", tr.callsign);
    }

    @Test
    public void aGuessedFirstSpeedIsNotReadAsAcceleration() {
        // No speed or heading reported: the first fix can only guess (0 kt north); the second measures them from
        // the two positions, and that jump from the guess must not become an acceleration or a turn.
        Sim sim = new Sim().plane("a", straight(400, 540, 400));
        sim.sendGs = false;
        sim.sendTrack = false;
        sim.run(5);
        Track tr = sim.track("a");
        assertEquals(400, tr.gs, 5);
        assertEquals(90, tr.trk, 1);
        assertEquals(0, tr.a, 0);
        assertEquals(0, tr.w, 0);
    }

    @Test
    public void speedAndTrackAreWorkedOutWhenMissing() {
        Path p = straight(400, 540, 400);
        Sim sim = new Sim().plane("a", p);
        sim.sendGs = false;
        sim.sendTrack = false;
        // The first fix has nothing to work from (0 kt, north, as the mockup); the rates that the second fix
        // then measures halve away with each fix after it.
        sim.run(30);
        Track tr = sim.track("a");
        assertEquals(400, tr.gs, 1);
        assertEquals(90, tr.trk, 1);
        assertTrue(error(tr, p, sim.t()) < 2);
    }

    @Test
    public void constantAcceleration() {
        double a = 2; // kt/s
        Path p = t -> new double[] {300 + (250 * t + a / 2 * t * t) * PX_PER_KT, 600, 250 + a * t, 90};
        Sim sim = new Sim().plane("a", p);
        sim.run(30);
        Track tr = sim.track("a");
        // Smoothed half and half per fix: 2 * (1 - 0.5^n) after n fixes with a measured rate.
        assertEquals(a, tr.a, 0.05);
        double worst = 0;
        for (int i = 0; i < 30 * 8; i++) {
            sim.frame();
            worst = Math.max(worst, error(sim.track("a"), p, sim.t()));
        }
        assertTrue("worst " + worst, worst < 1);
    }

    @Test
    public void constantTurn() {
        double kt = 250, w = 3; // deg/s
        double r = kt * PX_PER_KT / Math.toRadians(w);
        Path p = t -> {
            double th = Math.toRadians(w * t);
            return new double[] {960 - r * Math.cos(th), 540 - r * Math.sin(th), kt, (Math.toDegrees(th) % 360 + 360) % 360};
        };
        Sim sim = new Sim().plane("a", p);
        sim.run(30);
        assertEquals(w, sim.track("a").w, 0.05);
        double worst = 0;
        for (int i = 0; i < 30 * 40; i++) {
            sim.frame();
            worst = Math.max(worst, error(sim.track("a"), p, sim.t()));
        }
        // The turn fades out between fixes (DECAY_S), so the model cuts the circle a little.
        assertTrue("worst " + worst, worst < 2);
    }

    @Test
    public void reportedTurnRateIsUsedFromTheFirstFix() {
        Sim sim = new Sim().plane("a", straight(400, 540, 300));
        sim.trackRate = 9; // clamped to MAX_W
        sim.run(0.5);
        assertEquals(Traffic.MAX_W, sim.track("a").w, 0);
    }

    @Test
    public void noJumpOnANewFixThatAgrees() {
        double kt = 250, w = 2;
        double r = kt * PX_PER_KT / Math.toRadians(w);
        Path p = t -> {
            double th = Math.toRadians(w * t);
            return new double[] {960 - r * Math.cos(th), 540 - r * Math.sin(th), kt, (Math.toDegrees(th) % 360 + 360) % 360};
        };
        Sim sim = new Sim().plane("a", p);
        sim.jitter = new Random(7);
        sim.run(3);
        double worst = 0;
        Track tr = sim.track("a");
        float px = tr.x, py = tr.y;
        for (int i = 0; i < 30 * 60; i++) {
            double t0 = sim.t();
            sim.frame();
            double[] a = p.at(t0), b = p.at(sim.t());
            // Drawn motion this frame against the true motion this frame.
            double dev = Math.hypot((tr.x - px) - (b[0] - a[0]), (tr.y - py) - (b[1] - a[1]));
            worst = Math.max(worst, dev);
            px = tr.x;
            py = tr.y;
        }
        assertTrue("worst " + worst, worst < 2);
    }

    @Test
    public void aFixThatDisagreesGlidesAndAFarOneJumps() {
        Path p = straight(400, 540, 300);
        Sim sim = new Sim().plane("a", p);
        sim.shiftFrom = 12;
        sim.shiftPx = 30;
        sim.run(11);
        Track tr = sim.track("a");
        float px = tr.x;
        double expected = 300 * PX_PER_KT * DT, worst = 0;
        for (int i = 0; i < 30 * 4; i++) {
            sim.frame();
            worst = Math.max(worst, Math.abs((tr.x - px) - expected));
            px = tr.x;
        }
        assertTrue("worst " + worst, worst < 2);
        sim.run(6);
        assertEquals(30, tr.x - p.at(sim.t())[0], 1); // and it gets there

        Sim far = new Sim().plane("a", p);
        far.shiftFrom = 12;
        far.shiftPx = 150; // beyond the 80 px a glide may cover: jump
        far.run(11);
        Track ft = far.track("a");
        float before = ft.x;
        far.run(1.5);
        assertTrue(ft.x - before > 140);
    }

    @Test
    public void fadesOutAfterTwoMissedPolls() {
        Sim sim = new Sim().plane("a", still(960, 540)).plane("b", still(500, 500));
        sim.hideFrom = 12;
        sim.run(15.9); // the poll at 12 missed it once
        Track tr = sim.track("a");
        assertNotNull(tr);
        assertFalse(tr.gone);
        assertEquals(1, tr.alpha, 0);
        assertEquals(2, sim.traffic.airborne());
        sim.run(0.2); // the poll at 16: twice
        assertTrue(tr.gone);
        assertTrue(tr.alpha < 1);
        assertEquals(1, sim.traffic.airborne());
        float last = tr.alpha;
        sim.run(1.5);
        assertTrue(tr.alpha < last);
        sim.run(0.5);
        assertEquals(null, sim.track("a"));
        assertEquals(1, sim.traffic.tracks().size());
    }

    @Test
    public void groundAircraftAreDotsNotTracks() {
        Sim sim = new Sim().plane("a", still(960, 540));
        sim.run(0.1);
        Sample g = new Sample();
        double[] ll = MvtWriter.latLon(F, 800, 600);
        g.hex = "g";
        g.lat = ll[0];
        g.lon = ll[1];
        g.ground = true;
        g.altFt = 0;
        List<Sample> list = new ArrayList<>(sim.poll(4).aircraft);
        list.add(g);
        sim.traffic.ingest(new Poll(PROVIDER0 + 4, list), MONO0 + 4);
        sim.traffic.update(DT, MONO0 + 4);
        assertEquals(1, sim.traffic.ground().size());
        assertEquals(800, sim.traffic.ground().get(0).x, 0.01);
        assertEquals(1, sim.traffic.tracks().size());
    }

    private static List<String> cardChanges(Sim sim, double seconds, List<Double> at) {
        List<String> seq = new ArrayList<>();
        String last = null;
        for (int i = 0, n = (int) Math.round(seconds / DT); i < n; i++) {
            sim.frame();
            String f = sim.traffic.featured(sim.mono);
            if (f != null && !f.equals(last)) {
                seq.add(f);
                at.add(sim.t());
            }
            last = f;
        }
        return seq;
    }

    @Test
    public void featuredRotatesEveryTenSecondsInHexOrder() {
        Sim sim = new Sim().plane("c3", still(1200, 700)).plane("a1", still(700, 400)).plane("b2", still(960, 540))
                .plane("z9", still(25, 540)); // too near the edge for the card
        List<Double> at = new ArrayList<>();
        List<String> seq = cardChanges(sim, 41, at);
        assertEquals(List.of("a1", "b2", "c3", "a1"), seq);
        for (int i = 1; i < at.size(); i++) assertEquals(Traffic.FEATURE_S, at.get(i) - at.get(i - 1), 0.05);
        // Not before it has faded in.
        assertTrue(at.get(0) >= 0.9 * Traffic.FADE_IN_S);
    }

    @Test
    public void aPlaneNearTheEdgeTakesItsTurn() {
        // 100 px in from the edge: well on the screen, so it is in the rotation from its first turn.
        Sim sim = new Sim().plane("a1", still(700, 400)).plane("b2", still(960, 540)).plane("c3", still(100, 980));
        List<Double> at = new ArrayList<>();
        assertEquals(List.of("a1", "b2", "c3"), cardChanges(sim, 25, at));
    }

    @Test
    public void aNewcomerGetsTheCardFirst() {
        Sim sim = new Sim().plane("c3", still(1200, 700)).plane("a1", still(700, 400)).plane("b2", still(960, 540))
                .joinsAt("ff", 4, still(1000, 600));
        List<Double> at = new ArrayList<>();
        List<String> seq = cardChanges(sim, 25, at);
        assertEquals("a1", seq.get(0));
        assertEquals("ff", seq.get(1));
        assertEquals(10, at.get(1) - at.get(0), 0.05);
    }
}
