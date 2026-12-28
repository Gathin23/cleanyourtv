package com.gathin.overhead;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.json.JSONException;
import org.junit.Test;

public class AdsbFiTest {
    private static String fixture() throws IOException {
        try (InputStream in = AdsbFiTest.class.getResourceAsStream("/adsbfi-sample.json")) {
            return new String(Http.readCapped(in, 1 << 20), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void urlUsesFourDecimalsAndTheQueryRadius() {
        Frame f = new Frame(51.4700, -0.4543, 20, 1920, 1080);
        assertEquals("https://opendata.adsb.fi/api/v3/lat/51.4700/lon/-0.4543/dist/13", AdsbFi.url(f));
    }

    @Test
    public void parsesTheFixture() throws Exception {
        Poll p = AdsbFi.parse(fixture());
        assertEquals(1764417600, p.now, 1e-6); // milliseconds turned into seconds
        // Tower and the aircraft without a position are left out.
        assertEquals(4, p.aircraft.size());

        Sample a = p.aircraft.get(0);
        assertEquals("4ca123", a.hex);
        assertEquals("TST123", a.callsign);
        assertEquals("G-TEST", a.reg);
        assertEquals("A320", a.type);
        assertEquals("AIRBUS A-320", a.desc);
        assertFalse(a.ground);
        assertEquals(12000, a.altFt, 0);
        assertEquals(310.5, a.gsKt, 0);
        assertEquals(85.2, a.trackDeg, 0);
        assertEquals(-640, a.vrFpm, 0); // baro_rate before geom_rate
        assertEquals(0.5, a.trackRate, 0);
        assertEquals(1764417600 - 1.2, a.posTime, 1e-6);

        Sample g = p.aircraft.get(1);
        assertEquals("4ca456", g.hex); // lower case, as the tracks are keyed
        assertTrue(g.ground);
        assertEquals(0, g.altFt, 0);

        Sample m = p.aircraft.get(2);
        assertEquals("", m.callsign);
        assertEquals("", m.reg);
        assertEquals(5000, m.altFt, 0); // geometric when there is no barometric
        assertTrue(Double.isNaN(m.gsKt));
        assertEquals(270, m.trackDeg, 0); // true heading when there is no track
        assertEquals(512, m.vrFpm, 0);
        assertTrue(Double.isNaN(m.trackRate));
        assertEquals(1764417600, m.posTime, 1e-6); // no seen_pos: now

        Sample n = p.aircraft.get(3);
        assertTrue(Double.isNaN(n.altFt));
        assertFalse(n.ground);
        assertEquals(0, n.vrFpm, 0);
    }

    @Test
    public void acceptsTheAircraftKeyAndSeconds() throws Exception {
        Poll p = AdsbFi.parse("{\"now\":1764417600.5,\"aircraft\":[{\"hex\":\"abc\",\"lat\":1,\"lon\":2,\"alt_baro\":100}]}");
        assertEquals(1764417600.5, p.now, 1e-9);
        assertEquals(1, p.aircraft.size());
        assertEquals(0, AdsbFi.parse("{\"now\":1,\"ac\":[]}").aircraft.size());
        assertEquals(0, AdsbFi.parse("{\"now\":1}").aircraft.size());
    }

    @Test
    public void helicoptersComeFromTheCategoryOrTheType() throws Exception {
        String at = "\"lat\":1,\"lon\":2,\"alt_baro\":900";
        Poll p = AdsbFi.parse("{\"now\":1,\"ac\":["
                + "{\"hex\":\"a\",\"category\":\"A7\"," + at + "},"
                + "{\"hex\":\"b\",\"t\":\"EC35\"," + at + "},"
                + "{\"hex\":\"c\",\"t\":\"R44\",\"category\":\"A1\"," + at + "},"
                + "{\"hex\":\"d\",\"t\":\"B738\",\"category\":\"A3\"," + at + "},"
                + "{\"hex\":\"e\"," + at + "}]}");
        assertTrue(p.aircraft.get(0).heli);
        assertTrue(p.aircraft.get(1).heli); // no category
        assertTrue(p.aircraft.get(2).heli); // a wrong category
        assertFalse(p.aircraft.get(3).heli);
        assertFalse(p.aircraft.get(4).heli);
    }

    @Test(expected = JSONException.class)
    public void anAnswerWithoutAClockIsRejected() throws Exception {
        AdsbFi.parse("{\"ac\":[]}");
    }
}
