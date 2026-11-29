package com.gathin.overhead;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Synthetic airports: the example location and made-up points, no real places. */
public class RoutesTest {
    private static final long NOW = 1_795_082_400_000L + 10 * 24 * 3600 * 1000L;
    private static final long DAY = 24 * 3600 * 1000L;
    // From the example location to a made-up point about 1000 km west-south-west.
    private static final Route R = new Route("AAA", "Origin", 51.4700, -0.4543, "BBB", "Destination", 48.0, -13.0, NOW - 10 * DAY);

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    /** A point on the way, a fraction of the way from origin to destination (straight in lat/lon is close enough). */
    private static double[] along(double f) {
        return new double[] {R.fromLat + f * (R.toLat - R.fromLat), R.fromLon + f * (R.toLon - R.fromLon)};
    }

    private static double toDest(double[] p) {
        return Routes.bearing(p[0], p[1], R.toLat, R.toLon);
    }

    @Test
    public void onTheWayAndHeadingThereIsPlausible() {
        double[] p = along(0.5);
        assertTrue(Routes.plausible(R, p[0], p[1], toDest(p), NOW));
        assertTrue(Routes.plausible(R, p[0], p[1], toDest(p) + 70, NOW));
        assertTrue(Routes.plausible(R, p[0], p[1], Double.NaN, NOW)); // no track: the heading can't be checked
    }

    @Test
    public void staleRoutesAreHidden() {
        double[] p = along(0.5);
        Route old = new Route("AAA", "", R.fromLat, R.fromLon, "BBB", "", R.toLat, R.toLon, NOW - 400 * DAY);
        assertFalse(Routes.plausible(old, p[0], p[1], toDest(p), NOW));
        Route unknown = new Route("AAA", "", R.fromLat, R.fromLon, "BBB", "", R.toLat, R.toLon, 0);
        assertFalse(Routes.plausible(unknown, p[0], p[1], toDest(p), NOW));
        // Even next to the airport.
        assertFalse(Routes.plausible(old, R.fromLat, R.fromLon + 0.1, 0, NOW));
    }

    @Test
    public void aBigDetourIsHidden() {
        // Far to the side of the line: via here is much more than 1.3 times the direct distance.
        double[] p = {55.5, -2.0};
        assertTrue(Routes.km(p[0], p[1], R.fromLat, R.fromLon) > 60);
        assertFalse(Routes.plausible(R, p[0], p[1], toDest(p), NOW));
    }

    @Test
    public void flyingAwayFromTheDestinationIsHidden() {
        double[] p = along(0.5);
        assertFalse(Routes.plausible(R, p[0], p[1], toDest(p) + 180, NOW));
        assertFalse(Routes.plausible(R, p[0], p[1], toDest(p) - 80, NOW));
    }

    @Test
    public void nearTheOriginOrDestinationOnlyTheAgeCounts() {
        // 20 km from the origin, climbing out the wrong way and off the line: still shown.
        double lat = R.fromLat + 0.18;
        assertTrue(Routes.km(lat, R.fromLon, R.fromLat, R.fromLon) < 60);
        assertTrue(Routes.plausible(R, lat, R.fromLon, toDest(new double[] {lat, R.fromLon}) + 180, NOW));
        // And on approach to the destination from the far side.
        assertTrue(Routes.plausible(R, R.toLat - 0.3, R.toLon - 0.3, 90, NOW));
    }

    @Test
    public void parsesHexdbAnswers() throws Exception {
        String json = "{\"flight\":\"TST123\",\"origin\":{\"icao\":\"EAAA\",\"iata\":\"AAA\",\"name\":\"Origin Intl\","
                + "\"latitude\":51.47,\"longitude\":-0.4543},\"destination\":{\"icao\":\"EBBB\",\"iata\":\"\","
                + "\"name\":\"Destination \",\"latitude\":48.0,\"longitude\":-13.0},\"updated_at\":\"2026-11-19T10:00:00Z\"}";
        Route r = Routes.parse(json);
        assertNotNull(r);
        assertEquals("AAA", r.fromCode);
        assertEquals("EBBB", r.toCode); // no IATA: ICAO
        assertEquals("Destination", r.toName);
        assertEquals(51.47, r.fromLat, 0);
        assertEquals(-13.0, r.toLon, 0);
        assertEquals(1795082400000L, r.updatedMs);
        assertNull(Routes.parse("{\"origin\":{\"iata\":\"AAA\",\"latitude\":1,\"longitude\":2}}"));
        assertEquals(1795082400000L, Routes.time("2026-11-19T11:00:00+01:00"));
        assertEquals(0, Routes.time("yesterday"));
        assertEquals(1795082400000L, Routes.time(1795082400));
    }

    @Test
    public void parsesAdsbdbAnswers() throws Exception {
        String json = "{\"response\":{\"flightroute\":{\"callsign\":\"DLH1HM\","
                + "\"airline\":{\"name\":\"Lufthansa\",\"icao\":\"DLH\"},"
                + "\"origin\":{\"iata_code\":\"MUC\",\"icao_code\":\"EDDM\",\"name\":\"Munich Airport\",\"latitude\":48.3538,\"longitude\":11.7861},"
                + "\"destination\":{\"iata_code\":\"\",\"icao_code\":\"EGLL\",\"name\":\"London Heathrow Airport\",\"latitude\":51.4706,\"longitude\":-0.46194}}}}";
        Object[] got = Routes.parseAdsbdb(json);
        Route r = (Route) got[0];
        assertEquals("MUC", r.fromCode);
        assertEquals("EGLL", r.toCode); // no IATA: the ICAO code
        assertEquals("Lufthansa", got[1]);
        assertNull(Routes.parseAdsbdb("{\"response\":\"unknown callsign\"}"));
        // An airline with no usable route still names the airline.
        Object[] noRoute = Routes.parseAdsbdb("{\"response\":{\"flightroute\":{\"airline\":{\"name\":\"Wizz Air\"}}}}");
        assertNull(noRoute[0]);
        assertEquals("Wizz Air", noRoute[1]);
        assertEquals("Wizz Air", Routes.parseAirline("{\"response\":[{\"name\":\"Wizz Air\",\"icao\":\"WZZ\"}]}"));
        assertEquals("", Routes.parseAirline("{\"response\":[]}"));
    }

    @Test
    public void onlyAirlineCallsignsHaveAPrefix() {
        assertEquals("WZZ", Routes.airlinePrefix("WZZ2PJ"));
        assertEquals("OXF", Routes.airlinePrefix("OXF14"));
        assertNull(Routes.airlinePrefix("FGJQK"));   // a registration
        assertNull(Routes.airlinePrefix("N4AP"));
        assertNull(Routes.airlinePrefix("NOPE1"));
    }

    @Test
    public void aRouteThatContradictsWhatWasSeenIsSkipped() throws Exception {
        File dir = tmp.newFolder();
        long upd = System.currentTimeMillis() - DAY;
        String body = "{\"origin\":{\"iata\":\"AAA\",\"name\":\"O\",\"latitude\":51.47,\"longitude\":-0.4543},"
                + "\"destination\":{\"iata\":\"BBB\",\"name\":\"D\",\"latitude\":48.0,\"longitude\":-13.0},\"updated_at\":" + upd / 1000 + "}";
        Http.Getter fake = (url, accept, max) -> {
            if (url.startsWith(Routes.API)) return body.getBytes(StandardCharsets.UTF_8);
            throw new HttpStatus(404);
        };
        double[] p = along(0.5);
        Routes routes = new Routes(dir, fake, 0);
        try {
            waitFor(routes, "TST123", p);
            assertNull(routes.peek("TST123", p[0], p[1], toDest(p), r -> "CCC".equals(r.toCode)));
            assertEquals("BBB", routes.peek("TST123", p[0], p[1], toDest(p), r -> "BBB".equals(r.toCode)).toCode);
        } finally {
            routes.close();
        }
    }

    @Test
    public void planesOnScreenArePrefetchedOnceAndTheCardsPlaneGoesFirst() throws Exception {
        File dir = tmp.newFolder();
        List<String> asked = Collections.synchronizedList(new ArrayList<>());
        java.util.concurrent.CountDownLatch hold = new java.util.concurrent.CountDownLatch(1);
        Http.Getter fake = (url, accept, max) -> {
            asked.add(url);
            if (url.equals(Routes.ADSBDB + "AAA1")) {
                try {
                    hold.await();
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
            }
            throw new HttpStatus(404);
        };
        Routes routes = new Routes(dir, fake, 0);
        try {
            routes.prefetch("AAA1"); // the worker starts on it and waits
            Thread.sleep(100);
            routes.prefetch("BBB2");
            routes.prefetch("CCC3");
            routes.peek("CCC3", 0, 0, 0); // the card's plane: next, ahead of BBB2
            for (int i = 0; i < 10; i++) {
                routes.prefetch("AAA1");
                routes.prefetch("BBB2");
                routes.prefetch("CCC3");
            }
            hold.countDown();
            for (int i = 0; i < 200 && asked.size() < 9; i++) Thread.sleep(10);
            Thread.sleep(100);
            // Each callsign asked once (adsbdb, its airline list, then hexdb.io), however often it was seen.
            assertEquals(List.of(Routes.ADSBDB + "AAA1", Routes.ADSBDB_AIRLINE + "AAA", Routes.API + "AAA1",
                    Routes.ADSBDB + "CCC3", Routes.ADSBDB_AIRLINE + "CCC", Routes.API + "CCC3",
                    Routes.ADSBDB + "BBB2", Routes.ADSBDB_AIRLINE + "BBB", Routes.API + "BBB2"), new ArrayList<>(asked));
            for (int i = 0; i < 10; i++) routes.peek("BBB2", 0, 0, 0);
            Thread.sleep(100);
            assertEquals(9, asked.size());
        } finally {
            routes.close();
        }
    }

    @Test
    public void callsignsAreCheckedBeforeTheyReachAUrlOrAFileName() {
        assertEquals("TST123", Routes.normalize(" tst123 "));
        assertNull(Routes.normalize("../etc"));
        assertNull(Routes.normalize(""));
        assertNull(Routes.normalize("A"));
        assertNull(Routes.normalize("TOOLONGCALL"));
    }

    @Test
    public void peekQueuesThenAnswersFromMemoryAndDisk() throws Exception {
        File dir = tmp.newFolder();
        List<String> asked = Collections.synchronizedList(new ArrayList<>());
        long upd = System.currentTimeMillis() - DAY;
        String body = "{\"origin\":{\"iata\":\"AAA\",\"name\":\"O\",\"latitude\":51.47,\"longitude\":-0.4543},"
                + "\"destination\":{\"iata\":\"BBB\",\"name\":\"D\",\"latitude\":48.0,\"longitude\":-13.0},\"updated_at\":" + upd / 1000 + "}";
        Http.Getter fake = (url, accept, max) -> {
            asked.add(url);
            if (url.endsWith("/TST123")) return body.getBytes(StandardCharsets.UTF_8);
            throw new HttpStatus(404);
        };
        double[] p = along(0.5);
        Routes routes = new Routes(dir, fake, 0);
        try {
            assertNull(routes.peek("TST123", p[0], p[1], toDest(p))); // not known yet: queued
            assertNull(routes.peek("NOPE1", p[0], p[1], 0));
            Route r = waitFor(routes, "TST123", p);
            assertEquals("BBB", r.toCode);
            // The same aircraft flying the other way: known route, but not shown.
            assertNull(routes.peek("TST123", p[0], p[1], toDest(p) + 180));
            for (int i = 0; i < 20; i++) routes.peek("NOPE1", p[0], p[1], 0);
            Thread.sleep(200);
            // adsbdb first (and its airline list for an airline callsign it doesn't know), then hexdb.io; each once.
            // Which callsign goes first doesn't matter: the newest card plane jumps the queue.
            List<String> got = new ArrayList<>(asked);
            assertEquals(5, got.size());
            assertTrue(got.indexOf(Routes.ADSBDB + "TST123") < got.indexOf(Routes.ADSBDB_AIRLINE + "TST"));
            assertTrue(got.indexOf(Routes.ADSBDB_AIRLINE + "TST") < got.indexOf(Routes.API + "TST123"));
            assertTrue(got.indexOf(Routes.ADSBDB + "NOPE1") >= 0);
            assertTrue(got.indexOf(Routes.ADSBDB + "NOPE1") < got.indexOf(Routes.API + "NOPE1"));
        } finally {
            routes.close();
        }
        // A new session reads the disk cache, without asking.
        Http.Getter offline = (url, accept, max) -> {
            throw new IOException("offline");
        };
        Routes again = new Routes(dir, offline, 0);
        try {
            assertEquals("AAA", waitFor(again, "TST123", p).fromCode);
        } finally {
            again.close();
        }
    }

    private static Route waitFor(Routes routes, String cs, double[] p) throws InterruptedException {
        for (int i = 0; i < 200; i++) {
            Route r = routes.peek(cs, p[0], p[1], toDest(p));
            if (r != null) return r;
            Thread.sleep(10);
        }
        throw new AssertionError("no route for " + cs);
    }
}
