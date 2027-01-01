package com.gathin.overhead;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

public class ConfigTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void noFileGivesTheDefaults() {
        Config c = Config.parse(null);
        assertEquals(51.4700, c.lat, 0);
        assertEquals(-0.4543, c.lon, 0);
        assertEquals(20, c.radiusKm);
        assertEquals("radar", c.style);
        assertEquals("aviation", c.units);
        assertFalse(c.metric());
    }

    @Test
    public void readsEveryKey() {
        Config c = Config.parse("# example\nlat=51.5\nlon = -0.45\r\nradius_km=40\nstyle=Aurora\nunits=metric\n");
        assertEquals(51.5, c.lat, 0);
        assertEquals(-0.45, c.lon, 0);
        assertEquals(40, c.radiusKm);
        assertEquals("aurora", c.style);
        assertTrue(c.metric());
    }

    @Test
    public void aBadValueFallsBackToItsDefaultOnly() {
        Config c = Config.parse("radius_km=4\nstyle=neon\nunits=imperial\nlat=10\nlon=20\n");
        assertEquals(20, c.radiusKm);
        assertEquals("radar", c.style);
        assertEquals("aviation", c.units);
        assertEquals(10, c.lat, 0);
        assertEquals(20, c.lon, 0);
        assertEquals(125, Config.parse("radius_km=125").radiusKm);
        assertEquals(5, Config.parse("radius_km=5").radiusKm);
        assertEquals(20, Config.parse("radius_km=126").radiusKm);
        assertEquals(20, Config.parse("radius_km=12.5").radiusKm);
        assertEquals(20, Config.parse("radius_km=-10").radiusKm);
    }

    @Test
    public void latAndLonOnlyCountTogether() {
        Config c = Config.parse("lat=10\nlon=nope\n");
        assertEquals(51.4700, c.lat, 0);
        assertEquals(-0.4543, c.lon, 0);
        c = Config.parse("lon=20\n");
        assertEquals(51.4700, c.lat, 0);
        assertEquals(-0.4543, c.lon, 0);
    }

    @Test
    public void coordinatesAreCheckedStrictly() {
        assertEquals(-0.4543, Config.coordinate("-0.4543", 85), 0);
        assertEquals(12.5, Config.coordinate("12,5", 85), 0);
        assertEquals(85, Config.coordinate("85", 85), 0);
        assertNull(Config.coordinate("85.1", 85));
        assertNull(Config.coordinate("-181", 180));
        assertNull(Config.coordinate("NaN", 85));
        assertNull(Config.coordinate("Infinity", 85));
        assertNull(Config.coordinate("1e1", 85));
        assertNull(Config.coordinate("0x10", 85));
        assertNull(Config.coordinate("1-2", 85));
        assertNull(Config.coordinate("", 85));
        assertNull(Config.coordinate(null, 85));
        assertNull(Config.coordinate("..", 85));
    }

    @Test
    public void textRoundTrips() {
        Config c = new Config();
        c.lat = -12.3456789;
        c.lon = 100;
        c.radiusKm = 60;
        c.style = "chart";
        c.units = "metric";
        c.hud = "diagonal";
        c.centreMark = "off";
        c.trail = "120s";
        c.clockSize = 150;
        c.cardSize = 200;
        c.labelSize = 115;
        c.runwayInfo = "on";
        c.runwayAirport = "LHBP";
        c.busyPlaces = "on";
        c.autoLocation = true;
        String text = c.text();
        assertEquals("lat=-12.345679\nlon=100.0000\nradius_km=60\nstyle=chart\nunits=metric\nhud=diagonal\ncentre_mark=off\n"
                + "trail=120s\nclock_size=150\ncard_size=200\nlabel_size=115\nrunway_info=on\nrunway_airport=LHBP\nbusy_places=on\nauto_location=on\n", text);
        Config back = Config.parse(text);
        assertEquals(-12.345679, back.lat, 0);
        assertEquals(100, back.lon, 0);
        assertEquals(60, back.radiusKm);
        assertEquals("chart", back.style);
        assertEquals("metric", back.units);
        assertEquals("diagonal", back.hud);
        assertEquals("off", back.centreMark);
        assertEquals("120s", back.trail);
        assertEquals(150, back.clockSize);
        assertEquals(200, back.cardSize);
        assertEquals(115, back.labelSize);
        assertEquals("on", back.runwayInfo);
        assertEquals("LHBP", back.runwayAirport);
        assertEquals("on", back.busyPlaces);
        assertTrue(new Config(back).autoLocation);
        assertFalse(Config.parse("auto_location=yes").autoLocation);
        assertFalse(Config.parse("lat=10\nlon=20").autoLocation);
        assertEquals(text, new Config(back).text());
        assertEquals("lat=51.4700\nlon=-0.4543\nradius_km=20\nstyle=radar\nunits=aviation\nhud=rotate\ncentre_mark=auto\n"
                + "trail=short\nclock_size=100\ncard_size=100\nlabel_size=100\nrunway_info=off\nrunway_airport=auto\nbusy_places=off\nauto_location=off\n",
                new Config().text());
    }

    @Test
    public void stepsRoundTheChoices() {
        assertEquals("minimal", Config.stepStyle("radar", 1));
        assertEquals("dusk", Config.stepStyle("minimal", 1));
        assertEquals("retro", Config.stepStyle("dusk", 1));
        assertEquals("dusk", Config.parse("style=Dusk\n").style);
        assertEquals("aurora", Config.stepStyle("radar", -1));
        assertEquals("radar", Config.stepStyle("aurora", 1));
        assertEquals("minimal", Config.stepStyle("unknown", 1));
        assertEquals(30, Config.nextRadius(20));
        assertEquals(30, Config.nextRadius(25));
        assertEquals(5, Config.nextRadius(125));
        assertEquals("metric", Config.nextUnits("aviation"));
        assertEquals("aviation", Config.nextUnits("metric"));
        assertEquals("diagonal", Config.nextHud("rotate"));
        assertEquals("rotate", Config.nextHud("diagonal"));
        assertEquals("diagonal", Config.nextHud("bogus"));
        assertEquals("on", Config.nextCentreMark("auto"));
        assertEquals("off", Config.nextCentreMark("on"));
        assertEquals("auto", Config.nextCentreMark("off"));
        assertEquals("on", Config.nextCentreMark("bogus"));
        assertEquals("auto", new Config().centreMark);
        assertEquals("on", Config.parse("centre_mark=ON\n").centreMark);
        assertEquals("auto", Config.parse("centre_mark=maybe\n").centreMark);
    }

    @Test
    public void trailTakesTheListedLengthsOnly() {
        assertEquals("short", new Config().trail);
        for (String t : Config.TRAILS) assertEquals(t, Config.parse("trail=" + t + "\n").trail);
        assertEquals("full", Config.parse("trail=FULL\n").trail);
        assertEquals("40km", Config.parse("trail=40KM\n").trail);
        assertEquals("10km", Config.parse("trail=10\n").trail);   // a bare number is km
        assertEquals("short", Config.parse("trail=7km\n").trail);
        assertEquals("short", Config.parse("trail=45s\n").trail);
        assertEquals("short", Config.parse("trail=30\n").trail);   // 30 km is not a choice
        assertEquals("short", Config.parse("trail=long\n").trail);
        assertEquals("short", Config.parse("trail=\n").trail);
        assertEquals("60s", Config.nextTrail("30s"));
        assertEquals("2km", Config.nextTrail("300s"));
        assertEquals("full", Config.nextTrail("40km"));
        assertEquals("short", Config.nextTrail("full"));
        assertEquals("30s", Config.nextTrail("short"));
        assertEquals("30s", Config.nextTrail("bogus"));
        assertEquals(30, Config.trailNumber("30s"));
        assertEquals(40, Config.trailNumber("40km"));
        assertEquals(0, Config.trailNumber("short"));
        assertEquals(0, Config.trailNumber("full"));
        assertEquals(0, Config.trailNumber("5m"));
        assertEquals(0, Config.trailNumber(null));
    }

    @Test
    public void textSizesTakeThePresetsOnly() {
        Config d = new Config();
        assertEquals(100, d.clockSize);
        assertEquals(100, d.cardSize);
        assertEquals(100, d.labelSize);
        Config c = Config.parse("clock_size=200\ncard_size=130\nlabel_size=175\n");
        assertEquals(200, c.clockSize);
        assertEquals(130, c.cardSize);
        assertEquals(175, c.labelSize);
        c = Config.parse("clock_size=120\ncard_size=150%\nlabel_size=-100\n");
        assertEquals(100, c.clockSize);
        assertEquals(100, c.cardSize);
        assertEquals(100, c.labelSize);
        assertEquals(100, Config.parse("clock_size=99999999999\n").clockSize);
        assertEquals(115, Config.nextSize(100));
        assertEquals(150, Config.nextSize(130));
        assertEquals(100, Config.nextSize(200));
        assertEquals(115, Config.nextSize(101));
    }

    @Test
    public void theLargestTextStillFitsA1080pScreen() {
        // 1920 x 1080, u = 1, retro's big 1.3, 200%: the card (520 x 154 at 3 lines) and the clock (78 tall) fit
        // inside the 56 px padding without being clamped; a narrow screen clamps the card to its width.
        float u = 1, pad = 56 * u, k = 1.3f * u * 2f;
        float card = Config.fit(k, 520, 154, 1920 - 2 * pad, (1080 - 2 * pad) * .6f);
        assertEquals(k, card, 0);
        assertTrue(520 * card <= 1920 - 2 * pad && 154 * card <= 1080 - 2 * pad);
        float clock = Config.fit(k, 0, 78, 1920, (1080 - 2 * pad) / 3);
        assertEquals(k, clock, 0);
        assertTrue(78 * clock + 154 * card <= 1080 - 2 * pad);   // diagonal corners: one above the other at most
        float narrow = Config.fit(k, 520, 154, 1000 - 2 * pad, (1080 - 2 * pad) * .6f);
        assertEquals(1000 - 2 * pad, 520 * narrow, 1e-3);
        assertEquals(1f, Config.fit(1f, 520, 154, 1808, 580), 0);   // 100% is never touched
    }

    @Test
    public void hudCornersFollowTheMode() {
        assertEquals("rotate", new Config().hud);
        assertEquals("diagonal", Config.parse("hud=Diagonal\n").hud);
        assertEquals("rotate", Config.parse("hud=sideways\n").hud);
        assertArrayEquals(new int[] {0, 2, 3}, Config.hudCorners("rotate", 0));
        assertArrayEquals(new int[] {1, 3, 2}, Config.hudCorners("rotate", 1));
        assertArrayEquals(new int[] {2, 0, 3}, Config.hudCorners("rotate", 2));
        assertArrayEquals(new int[] {3, 1, 2}, Config.hudCorners("rotate", 7));
        assertArrayEquals(new int[] {1, 3, 2}, Config.hudCorners("diagonal", 0));
        assertArrayEquals(new int[] {3, 1, 2}, Config.hudCorners("diagonal", 1));
        assertArrayEquals(new int[] {1, 3, 2}, Config.hudCorners("diagonal", 2));
        for (long slot = 0; slot < 8; slot++) {
            int[] d = Config.hudCorners("diagonal", slot);
            assertTrue(d[0] != 0 && d[0] != 2 && d[1] != 0 && d[1] != 2);
            assertEquals(2, d[2]);
        }    }

    @Test
    public void theProviderOnlyServesTheSettingsFile() {
        assertEquals("settings.txt", Config.path(Collections.singletonList("settings.txt")));
        assertNull(Config.path(Collections.singletonList("map-x.bin")));
        assertNull(Config.path(Arrays.asList("..", "settings.txt")));
        assertNull(Config.path(Collections.emptyList()));
        assertNull(Config.path(null));
    }

    @Test
    public void saveAndLoad() throws Exception {
        File dir = tmp.newFolder();
        assertEquals("radar", Config.load(dir).style);
        Config c = new Config();
        c.style = "retro";
        assertTrue(Config.save(dir, c));
        assertEquals("retro", Config.load(dir).style);
        assertFalse(new File(dir, "settings.txt.tmp").exists());
        Files.write(new File(dir, "settings.txt").toPath(), new byte[20 * 1024]);
        assertEquals("radar", Config.load(dir).style);   // an oversized file is not read
        Files.write(new File(dir, "settings.txt").toPath(), "style=minimal".getBytes(StandardCharsets.UTF_8));
        assertEquals("minimal", Config.load(dir).style);
    }

    @Test
    public void runwayInfoAndAirport() {
        Config d = new Config();
        assertEquals("off", d.runwayInfo);
        assertFalse(d.runwayInfoOn());
        assertEquals("auto", d.runwayAirport);
        assertEquals("on", Config.nextRunwayInfo("off"));
        assertEquals("off", Config.nextRunwayInfo("on"));
        assertEquals("on", Config.nextRunwayInfo("bogus"));
        assertEquals("on", Config.parse("runway_info=ON\n").runwayInfo);
        assertTrue(Config.parse("runway_info=on\n").runwayInfoOn());
        assertEquals("off", Config.parse("runway_info=yes\n").runwayInfo);
        // IATA or ICAO, any case, stored in upper case; empty or auto is auto; anything else keeps the default.
        assertEquals("BUD", Config.parse("runway_airport=bud\n").runwayAirport);
        assertEquals("LHBP", Config.parse("runway_airport= LhBp \n").runwayAirport);
        assertEquals("auto", Config.parse("runway_airport=\n").runwayAirport);
        assertEquals("auto", Config.parse("runway_airport=AUTO\n").runwayAirport);
        for (String bad : new String[] {"BU", "LHBPX", "LH1P", "B-D", "BÜD", "../x"}) {
            assertEquals(bad, "auto", Config.parse("runway_airport=" + bad + "\n").runwayAirport);
            assertNull(bad, Config.airport(bad));
        }
        assertEquals("auto", Config.airport(null));
        Config c = Config.parse("runway_info=on\nrunway_airport=lhbp\n");
        assertEquals(c.text(), new Config(c).text());
    }
}
