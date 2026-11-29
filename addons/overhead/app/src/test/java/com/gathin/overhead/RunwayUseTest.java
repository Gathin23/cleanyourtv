package com.gathin.overhead;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

public class RunwayUseTest {
    private static final String[] AGO = {"", " min ago"};

    // ---------- designators ----------

    @Test
    public void refTokensReadTheCommonForms() {
        assertArrayEquals(new String[] {"13L", "31R"}, RunwayUse.refTokens("13L/31R"));
        assertArrayEquals(new String[] {"13L", "31R"}, RunwayUse.refTokens("LHBP 13L-31R"));
        assertArrayEquals(new String[] {"09", "27"}, RunwayUse.refTokens("9/27"));
        assertArrayEquals(new String[] {"04", null}, RunwayUse.refTokens("04"));
        assertArrayEquals(new String[] {null, null}, RunwayUse.refTokens(""));
        assertArrayEquals(new String[] {null, null}, RunwayUse.refTokens("Grass strip"));
        assertArrayEquals(new String[] {null, null}, RunwayUse.refTokens("40/58"));
        assertEquals("31R", RunwayUse.reciprocal("13L"));
        assertEquals("36", RunwayUse.reciprocal("18"));
        assertEquals("09C", RunwayUse.reciprocal("27C"));
    }

    @Test
    public void refIsMatchedToTheEndsByBearing() {
        // A runway drawn from its south-east end to its north-west end (bearing about 312): x0 end lands 31.
        Runway r = new Runway("13R/31L", 1000, 600, 900, 510);
        assertArrayEquals(new String[] {"31L", "13R"}, RunwayUse.designators(r, Arrays.asList(r)));
        Runway one = new Runway("04", 0, 100, 70, 30);   // bearing 45
        assertArrayEquals(new String[] {"04", "22"}, RunwayUse.designators(one, Arrays.asList(one)));
        Runway back = new Runway("04", 70, 30, 0, 100);
        assertArrayEquals(new String[] {"22", "04"}, RunwayUse.designators(back, Arrays.asList(back)));
    }

    @Test
    public void withoutRefTheBearingAndTheParallelsGiveTheDesignator() {
        // Two east-west runways, one north of the other. Landing east (09), north is on the left.
        Runway north = new Runway("", 100, 100, 300, 100), south = new Runway("", 120, 160, 320, 160);
        List<Runway> two = Arrays.asList(north, south);
        assertArrayEquals(new String[] {"09L", "27R"}, RunwayUse.designators(north, two));
        assertArrayEquals(new String[] {"09R", "27L"}, RunwayUse.designators(south, two));
        // A third in between is C both ways; a crossing runway has no letter.
        Runway mid = new Runway("", 110, 130, 310, 130), cross = new Runway("", 200, 0, 200, 300);
        List<Runway> four = Arrays.asList(north, south, mid, cross);
        assertArrayEquals(new String[] {"09C", "27C"}, RunwayUse.designators(mid, four));
        assertArrayEquals(new String[] {"18", "36"}, RunwayUse.designators(cross, four));
        // Rounded to the nearest 10 degrees, 0 is 36: bearing 4 lands 36.
        Runway nearNorth = new Runway("", 0, 1000, 70, 0);
        assertEquals("36", RunwayUse.designators(nearNorth, Arrays.asList(nearNorth))[0]);
        // A letter in the ref wins over the order.
        Runway refd = new Runway("09R/27L", 100, 100, 300, 100);
        assertArrayEquals(new String[] {"09R", "27L"}, RunwayUse.designators(refd, Arrays.asList(refd, south)));
    }

    @Test
    public void tilePiecesJoinIntoOneRunway() {
        List<Runway> parts = new ArrayList<>(Arrays.asList(
                new Runway("13L/31R", 0, 0, 100, 100),
                new Runway("13L/31R", 98, 98, 160, 160.5f),    // the next tile, with the tiles' overlap
                new Runway("", 159, 159, 200, 200),           // no ref: still a piece of it
                new Runway("13R/31L", 0, 50, 100, 150),       // parallel, 35 px off: another runway
                new Runway("", 300, 300, 400, 400)));         // on the line, but far beyond the end
        List<Runway> out = MapBuilder.joinRunways(parts, 20);
        assertEquals(3, out.size());
        Runway a = out.get(0);
        assertEquals("13L/31R", a.ref);
        assertEquals(0, a.x0, 0.5);
        assertEquals(0, a.y0, 0.5);
        assertEquals(200, a.x1, 0.5);
        assertEquals(200, a.y1, 0.5);
        assertEquals("13R/31L", out.get(1).ref);
    }

    // ---------- the aerodrome ----------

    private static MapData map(List<Label> labels, Runway... runways) {
        return new MapData(new EnumMap<>(Layer.class), labels, new ArrayList<>(Arrays.asList(runways)));
    }

    @Test
    public void autoTakesTheNearestAerodromeWithRunwaysAndCodesMatchEitherWay() {
        Frame f = new Frame(51.47, -0.4543, 20, 1920, 1080);   // 20.8 m/px
        List<Label> labels = new ArrayList<>();
        labels.add(new Label("airport", "AAA", "EAAA", 1000, 540, 0));   // near the centre, but no runway
        labels.add(new Label("airport", "BBB", "EBBB", 1400, 540, 0));
        labels.add(new Label("airfield", "ECCC", "ECCC", 400, 540, 0));
        labels.add(new Label("city", "Testcity", 960, 540, 0));
        Runway b = new Runway("09/27", 1350, 545, 1450, 545), c = new Runway("", 380, 500, 420, 580);
        MapData m = map(labels, b, c);
        assertEquals("BBB", RunwayUse.create(m, f, "auto").code);
        assertEquals("BBB", RunwayUse.create(m, f, "").code);
        assertEquals("BBB", RunwayUse.create(m, f, "ebbb").code);
        assertEquals("BBB", RunwayUse.create(m, f, "bbb").code);
        assertEquals("ECCC", RunwayUse.create(m, f, "ECCC").code);
        assertNull(RunwayUse.create(m, f, "AAA"));      // in the map, but no runway within 4 km
        assertNull(RunwayUse.create(m, f, "ZZZ"));      // not in the map
        assertNull(RunwayUse.create(null, f, "auto"));
        assertNull(RunwayUse.create(map(new ArrayList<>()), f, "auto"));
    }

    // ---------- evidence, synthetic ----------

    /** An east-west runway 3 km long through the centre, at 10 m/px: 09 lands east from x 810, 27 west from 1110. */
    private static final class Strip {
        final Frame f = new Frame(51.47, -0.4543, 9.6, 1920, 1080);   // 10 m/px
        final RunwayUse ru;
        double t = 1000;

        Strip() {
            List<Label> labels = new ArrayList<>();
            labels.add(new Label("airport", "TST", "ETST", 960, 540, 0));
            ru = RunwayUse.create(map(labels, new Runway("09/27", 810, 540, 1110, 540)), f, "auto");
            assertNotNull(ru);
        }

        /** One fix at screen (x, y); alt NaN means on the ground. */
        void fix(String hex, float x, float y, double alt, double gs, double trk, double vr) {
            fix(hex, x, y, alt, gs, trk, vr, 0);
        }

        void fix(String hex, float x, float y, double alt, double gs, double trk, double vr, double age) {
            t += 4;
            Sample s = new Sample();
            s.hex = hex;
            s.x = x;
            s.y = y;
            s.ground = Double.isNaN(alt);
            s.altFt = s.ground ? 0 : alt;
            s.gsKt = gs;
            s.trackDeg = trk;
            s.vrFpm = vr;
            s.posTime = t - age;
            ru.observe(s, t, t);
        }
    }

    @Test
    public void anApproachIsALandingOnThatEnd() {
        Strip s = new Strip();
        s.fix("a", 810 - 500, 545, 2000, 150, 92, -700);   // 5 km out, 50 m off the centreline
        assertEquals("09", s.ru.designator(RunwayUse.LANDING));
        assertNull(s.ru.designator(RunwayUse.TAKEOFF));
    }

    @Test
    public void eachAircraftRemembersItsOwnLandingOrTakeOff() {
        Strip s = new Strip();
        s.fix("a", 810 - 500, 545, 2000, 150, 92, -700);    // lands 09
        s.fix("b", 1110 + 300, 538, 1500, 170, 90, 2000);   // takes off 09
        RunwayUse.Sign a = s.ru.sign("a", s.t), b = s.ru.sign("b", s.t);
        assertEquals(RunwayUse.LANDING, a.mode);
        assertEquals("09", a.designator);
        assertEquals(RunwayUse.TAKEOFF, b.mode);
        assertNull(s.ru.sign("c", s.t));
        assertNull(s.ru.sign("a", s.t + RunwayUse.SIGN_S + 1));   // too old for the card
        assertTrue(s.ru.is("TST"));
        assertTrue(s.ru.is("etst"));
        assertFalse(s.ru.is("LHR"));
    }

    @Test
    public void whatIsNotAnApproachIsNot() {
        Strip s = new Strip();
        s.fix("a", 810 - 500, 581, 2000, 150, 90, -700);     // 410 m off the centreline (400 m is the limit)
        s.fix("b", 810 - 500, 540, 2000, 150, 110, -700);    // 20 deg off the runway's direction
        s.fix("c", 810 - 500, 540, 5000, 150, 90, -700);     // too high
        s.fix("d", 810 - 500, 540, 2000, 150, 90, -100);     // not descending
        s.fix("e", 810 - 900, 540, 2000, 150, 90, -700);     // 9 km out
        s.fix("f", 810 - 500, 540, 2000, 150, 90, -700, 12); // a stale position, repeated by the provider
        assertNull(s.ru.designator(RunwayUse.LANDING));
        assertNull(s.ru.designator(RunwayUse.TAKEOFF));
        assertEquals(0, s.ru.version());
    }

    @Test
    public void aClimbPastTheFarEndIsATakeOff() {
        Strip s = new Strip();
        s.fix("a", 1110 + 300, 538, 1500, 170, 90, 2000);   // east of the field, heading east: 09
        assertEquals("09", s.ru.designator(RunwayUse.TAKEOFF));
        s.fix("b", 810 - 300, 540, 1500, 170, 270, 2000);           // west of the field, heading west: 27
        assertEquals("27", s.ru.designator(RunwayUse.TAKEOFF));
    }

    @Test
    public void anAcceleratingRollIsATakeOffAndASlowingOneIsNot() {
        Strip s = new Strip();
        // A landing that slows down along the runway (no track, as ground fixes often are).
        s.fix("l", 900, 541, Double.NaN, 120, Double.NaN, 0);
        s.fix("l", 960, 541, Double.NaN, 90, Double.NaN, 0);
        s.fix("l", 1000, 541, Double.NaN, 60, Double.NaN, 0);
        assertNull(s.ru.designator(RunwayUse.TAKEOFF));
        // A take-off roll westwards: faster each fix, its direction from the two positions.
        s.fix("t", 1080, 539, Double.NaN, 20, Double.NaN, 0);
        s.fix("t", 1060, 539, Double.NaN, 35, Double.NaN, 0);   // faster, but under 40 kt
        assertNull(s.ru.designator(RunwayUse.TAKEOFF));
        s.fix("t", 1020, 539, Double.NaN, 80, Double.NaN, 0);
        assertEquals("27", s.ru.designator(RunwayUse.TAKEOFF));
    }

    @Test
    public void theOtherDirectionClearsTheOtherMode() {
        Strip s = new Strip();
        s.fix("a", 810 - 500, 540, 2000, 150, 90, -700);
        s.fix("b", 1110 + 300, 540, 1500, 170, 90, 2000);
        assertEquals("09", s.ru.designator(RunwayUse.LANDING));
        assertEquals("09", s.ru.designator(RunwayUse.TAKEOFF));
        int v = s.ru.version();
        // The wind turned: a landing on 27. The take-off on 09 is no longer what happens.
        s.fix("c", 1110 + 500, 540, 2000, 150, 270, -700);
        assertEquals("27", s.ru.designator(RunwayUse.LANDING));
        assertNull(s.ru.designator(RunwayUse.TAKEOFF));
        assertTrue(s.ru.version() > v);
    }

    @Test
    public void theLine() {
        Strip s = new Strip();
        CharBuf b = new CharBuf();
        assertFalse(s.ru.text(b, "landing", "taking off", "runway", AGO, s.t));
        assertEquals(0, b.len);
        s.fix("a", 810 - 500, 540, 2000, 150, 90, -700);
        assertTrue(s.ru.text(b, "landing", "taking off", "runway", AGO, s.t));
        assertEquals("TST · landing 09", new String(b.chars, 0, b.len));
        s.fix("b", 1110 + 300, 540, 1500, 170, 90, 2000);
        s.ru.text(b, "landing", "taking off", "runway", AGO, s.t);
        assertEquals("TST · runway 09", new String(b.chars, 0, b.len));
        s.ru.text(b, "landing", "taking off", "runway", AGO, s.t + 599);
        assertEquals("TST · runway 09", new String(b.chars, 0, b.len));
        s.ru.text(b, "leszállás", "felszállás", "pálya", new String[] {"", " perce"}, s.t + 13 * 60 + 5);
        assertEquals("TST · pálya 09 · 13 perce", new String(b.chars, 0, b.len));
    }

    // ---------- real polls at LHBP ----------

    private static final double LHBP_LAT = 47.43933, LHBP_LON = 19.26181;

    /**
     * Budapest's two runways as OpenFreeMap's tiles cut them (z13, three and two pieces), in degrees: public airport
     * geometry, read from the tiles.
     */
    private static MapData lhbp(Frame f) {
        double[][] pieces = {
            {47.44541, 19.25756, 47.42762, 19.28630}, {47.42855, 19.28479, 47.42367, 19.29268},
            {47.42452, 19.29131, 47.42297, 19.29381},
            {47.43141, 19.24873, 47.44870, 19.22076}, {47.43049, 19.25022, 47.43226, 19.24736},
        };
        String[] refs = {"13L/31R", "13L/31R", "13L/31R", "13R/31L", "13R/31L"};
        List<Runway> parts = new ArrayList<>();
        float[] a = new float[2], b = new float[2];
        for (int i = 0; i < pieces.length; i++) {
            f.toScreen(pieces[i][0], pieces[i][1], a);
            f.toScreen(pieces[i][2], pieces[i][3], b);
            parts.add(new Runway(refs[i], a[0], a[1], b[0], b[1]));
        }
        List<Label> labels = new ArrayList<>();
        f.toScreen(LHBP_LAT, LHBP_LON, a);
        labels.add(new Label("airport", "BUD", "LHBP", a[0], a[1], 0));
        return new MapData(new EnumMap<>(Layer.class), labels, MapBuilder.joinRunways(parts, f.mpp));
    }

    private static JSONObject recordings() throws IOException, JSONException {
        try (InputStream in = RunwayUseTest.class.getResourceAsStream("/lhbp-runway13.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8)).getJSONObject("sequences");
        }
    }

    @Test
    public void lhbpRunwaysFromTheTiles() {
        Frame f = new Frame(LHBP_LAT, LHBP_LON, 20, 1920, 1080);
        MapData m = lhbp(f);
        assertEquals(2, m.runways.size());
        // 13L/31R is 3.7 km long, 13R/31L 3.0 km.
        assertEquals(3700, m.runways.get(0).length() * f.mpp, 60);
        assertEquals(3010, m.runways.get(1).length() * f.mpp, 60);
    }

    /**
     * The recorded polls through Traffic, as on the TV: arrivals descend on 13R, departures climb out of 13L (and
     * roll along it). That is what the data says: the arrivals fly within a few metres of 13R's extended centreline
     * (and some 1.6 km off 13L's); the climbing departures are on 13L's.
     */
    @Test
    public void realPollsAtBudapestShowLanding13RTakingOff13L() throws Exception {
        Frame f = new Frame(LHBP_LAT, LHBP_LON, 20, 1920, 1080);
        MapData m = lhbp(f);
        JSONObject seqs = recordings();
        Map<String, Set<String>> byResult = new HashMap<>();
        for (String name : new String[] {"landing13R_climb13L", "roll13L_a", "roll13L_b"}) {
            Traffic traffic = new Traffic(f);
            RunwayUse ru = RunwayUse.create(m, f, "BUD");
            assertNotNull(ru);
            traffic.setRunways(ru);
            // Per aircraft too, to count which ones gave evidence for what.
            Map<String, RunwayUse> each = new HashMap<>();
            JSONArray polls = seqs.getJSONArray(name);
            for (int i = 0; i < polls.length(); i++) {
                Poll p = AdsbFi.parse(polls.getJSONObject(i).toString());
                traffic.ingest(p, p.now);
                traffic.update(0, p.now);
                for (Sample s : p.aircraft) {
                    RunwayUse own = each.get(s.hex);
                    if (own == null) each.put(s.hex, own = RunwayUse.create(m, f, "LHBP"));
                    own.observe(s, p.now, p.now);   // x, y were set by Traffic
                }
            }
            for (Map.Entry<String, RunwayUse> e : each.entrySet()) {
                String l = e.getValue().designator(RunwayUse.LANDING), t = e.getValue().designator(RunwayUse.TAKEOFF);
                if (l != null) byResult.computeIfAbsent("landing " + l, k -> new HashSet<>()).add(e.getKey());
                if (t != null) byResult.computeIfAbsent("taking off " + t, k -> new HashSet<>()).add(e.getKey());
            }
            CharBuf b = new CharBuf();
            ru.text(b, "landing", "taking off", "runway", AGO, polls.getJSONObject(polls.length() - 1).getDouble("now") / 1000);
            System.out.println(name + ": " + new String(b.chars, 0, b.len));
            if (name.startsWith("landing")) {
                assertEquals("BUD · landing 13R · taking off 13L", new String(b.chars, 0, b.len));
            } else {
                assertEquals("13L", ru.designator(RunwayUse.TAKEOFF));
            }
        }
        System.out.println("aircraft per result: " + byResult);
        assertEquals(new HashSet<>(Arrays.asList("landing 13R", "taking off 13L")), byResult.keySet());
        assertTrue(byResult.get("landing 13R").size() >= 1);
        assertTrue(byResult.get("taking off 13L").size() >= 3);
    }
}
