package io.github.maxhayim.smarthome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Against the shapes Home Assistant's REST API documents for GET /api/states and the service calls. */
public class HaTest {
    // The documented example, plus one entity of each kind this app shows, as Home Assistant reports them.
    static final String STATES = "["
            + "{\"attributes\":{},\"entity_id\":\"sun.sun\",\"last_changed\":\"2016-05-30T21:43:32.418320+00:00\",\"state\":\"below_horizon\"},"
            + "{\"attributes\":{},\"entity_id\":\"process.Dropbox\",\"last_changed\":\"22016-05-30T21:43:32.418320+00:00\",\"state\":\"on\"},"
            + "{\"entity_id\":\"light.living_room\",\"state\":\"on\",\"attributes\":{\"friendly_name\":\"Living room\",\"brightness\":153}},"
            + "{\"entity_id\":\"light.hall\",\"state\":\"off\",\"attributes\":{\"friendly_name\":\"Hall\",\"brightness\":null}},"
            + "{\"entity_id\":\"switch.fan_plug\",\"state\":\"off\",\"attributes\":{\"friendly_name\":\"Fan plug\"}},"
            + "{\"entity_id\":\"scene.good_night\",\"state\":\"2026-10-22T21:00:00+00:00\",\"attributes\":{\"friendly_name\":\"Good night\"}},"
            + "{\"entity_id\":\"climate.nursery\",\"state\":\"heat\",\"attributes\":{\"friendly_name\":\"Nursery\",\"current_temperature\":21.4,\"temperature\":22}},"
            + "{\"entity_id\":\"sensor.nursery_temperature\",\"state\":\"21.43\",\"attributes\":{\"friendly_name\":\"Nursery temperature\",\"device_class\":\"temperature\",\"unit_of_measurement\":\"°C\"}},"
            + "{\"entity_id\":\"sensor.nursery_humidity\",\"state\":\"48\",\"attributes\":{\"friendly_name\":\"Nursery humidity\",\"device_class\":\"humidity\",\"unit_of_measurement\":\"%\"}},"
            + "{\"entity_id\":\"sensor.power\",\"state\":\"120\",\"attributes\":{\"device_class\":\"power\",\"unit_of_measurement\":\"W\"}},"
            + "{\"entity_id\":\"binary_sensor.front_door\",\"state\":\"off\",\"attributes\":{\"friendly_name\":\"Front door\",\"device_class\":\"door\"}},"
            + "{\"entity_id\":\"binary_sensor.motion\",\"state\":\"on\",\"attributes\":{\"device_class\":\"motion\"}},"
            + "{\"entity_id\":\"lock.front_door\",\"state\":\"locked\",\"attributes\":{\"friendly_name\":\"Front door lock\"}},"
            + "{\"entity_id\":\"light.garage\",\"state\":\"unavailable\",\"attributes\":{\"friendly_name\":\"Garage\"}},"
            + "{\"entity_id\":\"weather.home\",\"state\":\"partlycloudy\",\"attributes\":{\"friendly_name\":\"Home\",\"temperature\":21.3}},"
            + "{\"entity_id\":\"sensor.station_e10\",\"state\":\"1.689\",\"attributes\":{\"friendly_name\":\"E10\",\"unit_of_measurement\":\"€/L\"}},"
            + "{\"entity_id\":\"sensor.station_diesel\",\"state\":\"1.549\",\"attributes\":{\"friendly_name\":\"Diesel\",\"unit_of_measurement\":\"EUR/L\"}},"
            + "{\"entity_id\":\"sensor.other_money\",\"state\":\"12\",\"attributes\":{\"friendly_name\":\"Balance\",\"unit_of_measurement\":\"USD\"}}"
            + "]";

    private static Ha.Entity find(List<Ha.Entity> all, String id) {
        for (Ha.Entity e : all) if (e.id.equals(id)) return e;
        return null;
    }

    @Test
    public void keepsOnlyWhatTheScreenShowsInSections() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        assertNull(find(all, "sun.sun"));
        assertNull(find(all, "sensor.power"));
        assertNull(find(all, "binary_sensor.motion"));
        assertNull("non-euro money stays out", find(all, "sensor.other_money"));
        assertEquals(Ha.Kind.WEATHER, all.get(0).kind);
        assertEquals(Ha.Kind.LOCK, all.get(all.size() - 1).kind);
        assertEquals(13, all.size());
    }

    @Test
    public void aSceneThatNeverRanCanRun() throws Exception {
        // Home Assistant reports a scene as "unknown" until it has been activated once.
        List<Ha.Entity> all = Ha.parse("[{\"entity_id\":\"scene.never\",\"state\":\"unknown\",\"attributes\":{}},"
                + "{\"entity_id\":\"scene.gone\",\"state\":\"unavailable\",\"attributes\":{}}]");
        Ha.Entity never = find(all, "scene.never");
        assertTrue(never.available());
        assertEquals("Run", never.value(TestWords.EN));
        assertTrue(Ha.press(never) != null);
        assertNull(Ha.press(find(all, "scene.gone")));
    }

    @Test
    public void values() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        assertEquals("On · 60 %", find(all, "light.living_room").value(TestWords.EN));
        assertEquals("Off", find(all, "light.hall").value(TestWords.EN));
        assertEquals("21.4° → 22°", find(all, "climate.nursery").value(TestWords.EN));
        assertEquals("21.4°C", find(all, "sensor.nursery_temperature").value(TestWords.EN));
        assertEquals("48 %", find(all, "sensor.nursery_humidity").value(TestWords.EN));
        assertEquals("Closed", find(all, "binary_sensor.front_door").value(TestWords.EN));
        assertEquals("Locked", find(all, "lock.front_door").value(TestWords.EN));
        assertEquals("Unavailable", find(all, "light.garage").value(TestWords.EN));
        assertEquals("Run", find(all, "scene.good_night").value(TestWords.EN));
        assertEquals("21.3°", find(all, "weather.home").value(TestWords.EN));
        assertEquals("1.689 €/L", find(all, "sensor.station_e10").value(TestWords.EN));
        assertEquals("2.10", Ha.price("2.1"));
        assertEquals("2.00", Ha.price("2"));
        assertEquals("unknown", Ha.price("unknown"));
    }

    @Test
    public void glancePicksWeatherAndFuelPrices() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        Ha.Glance g = Ha.glance(all, Collections.emptyList());
        assertEquals("weather.home", g.weather.id);
        assertEquals("cloudy", g.icon);
        assertEquals(2, g.prices.size());
        assertEquals("21.3° · Diesel 1.549 EUR/L · E10 1.689 €/L", g.text);
        assertFalse(g.empty());
    }

    @Test
    public void glanceUsesNamedIdsInOrder() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        Ha.Glance g = Ha.glance(all, Arrays.asList("sensor.station_diesel", "weather.home", "sensor.station_e10"));
        assertEquals("weather.home", g.weather.id);
        assertEquals("sensor.station_diesel", g.prices.get(0).id);
        assertEquals("sensor.station_e10", g.prices.get(1).id);
        assertTrue(g.text.startsWith("21.3° · Diesel"));
    }

    @Test
    public void weatherAndPricesStayOutOfTheRemoteList() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        assertFalse(Ha.inList(find(all, "weather.home")));
        assertFalse(Ha.inList(find(all, "sensor.station_e10")));
        assertTrue(Ha.inList(find(all, "light.living_room")));
    }

    @Test
    public void weatherIcons() {
        assertEquals("clear", Ha.weatherIcon("sunny"));
        assertEquals("night", Ha.weatherIcon("clear-night"));
        assertEquals("rain", Ha.weatherIcon("pouring"));
        assertEquals("snow", Ha.weatherIcon("snowy"));
        assertEquals("storm", Ha.weatherIcon("lightning-rainy"));
        assertEquals("fog", Ha.weatherIcon("fog"));
        assertEquals("cloudy", Ha.weatherIcon("partlycloudy"));
        assertEquals("cloudy", Ha.weatherIcon("unknown-condition"));
    }

    @Test
    public void serviceCalls() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        Ha.Call scene = Ha.press(find(all, "scene.good_night"));
        assertEquals("/api/services/scene/turn_on", scene.path);
        assertEquals("{\"entity_id\":\"scene.good_night\"}", scene.body);
        assertEquals("/api/services/homeassistant/toggle", Ha.press(find(all, "switch.fan_plug")).path);
        Ha.Call dim = Ha.step(find(all, "light.living_room"), -1);
        assertEquals("/api/services/light/turn_on", dim.path);
        assertEquals("{\"entity_id\":\"light.living_room\",\"brightness_step_pct\":-10}", dim.body);
        Ha.Call warmer = Ha.step(find(all, "climate.nursery"), 1);
        assertEquals("/api/services/climate/set_temperature", warmer.path);
        assertEquals("{\"entity_id\":\"climate.nursery\",\"temperature\":22.5}", warmer.body);
    }

    @Test
    public void sensorsLocksAndUnavailableDoNothing() throws Exception {
        List<Ha.Entity> all = Ha.parse(STATES);
        assertNull("a TV remote never unlocks a door", Ha.press(find(all, "lock.front_door")));
        assertNull(Ha.step(find(all, "lock.front_door"), 1));
        assertNull(Ha.press(find(all, "sensor.nursery_temperature")));
        assertNull(Ha.press(find(all, "light.garage")));
        assertNull("switches don't dim", Ha.step(find(all, "switch.fan_plug"), 1));
        assertNull(Ha.press(find(all, "weather.home")));
    }

    @Test
    public void bigInstallationsAreCapped() throws Exception {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < 200; i++) {
            if (i > 0) b.append(',');
            b.append("{\"entity_id\":\"switch.s").append(i).append("\",\"state\":\"off\",\"attributes\":{}}");
        }
        assertEquals(Ha.MAX_ENTITIES, Ha.parse(b.append(']').toString()).size());
    }

    /** n entities of one shape: switch.s0…, sensor.p0… (a price) or weather.w0…. */
    private static void add(StringBuilder b, String kind, int n) {
        for (int i = 0; i < n; i++) {
            if (b.length() > 1) b.append(',');
            if (kind.equals("switch")) {
                b.append("{\"entity_id\":\"switch.s").append(i).append("\",\"state\":\"off\",\"attributes\":{}}");
            } else if (kind.equals("price")) {
                b.append("{\"entity_id\":\"sensor.p").append(i)
                        .append("\",\"state\":\"1.5\",\"attributes\":{\"unit_of_measurement\":\"€/L\"}}");
            } else {
                b.append("{\"entity_id\":\"weather.w").append(i)
                        .append("\",\"state\":\"sunny\",\"attributes\":{\"temperature\":20}}");
            }
        }
    }

    private static long listRows(List<Ha.Entity> all) {
        return all.stream().filter(Ha::inList).count();
    }

    @Test
    public void manyPricesDontPushTheSwitchesOut() throws Exception {
        StringBuilder b = new StringBuilder("[");
        add(b, "price", 80);
        add(b, "switch", 1);
        List<Ha.Entity> all = Ha.parse(b.append(']').toString());
        assertEquals(1, listRows(all));
        assertEquals(Ha.MAX_PRICES, Ha.glance(all, Collections.emptyList()).prices.size());
        assertEquals(1 + Ha.MAX_PRICES, all.size());
    }

    @Test
    public void manyWeathersDontPushTheSwitchesOut() throws Exception {
        StringBuilder b = new StringBuilder("[");
        add(b, "weather", 80);
        add(b, "switch", 1);
        List<Ha.Entity> all = Ha.parse(b.append(']').toString());
        assertEquals(1, listRows(all));
        assertEquals("weather.w0", Ha.glance(all, Collections.emptyList()).weather.id);
    }

    @Test
    public void theHeaderDoesntCountAgainstTheRowCap() throws Exception {
        StringBuilder b = new StringBuilder("[");
        add(b, "price", 6);
        add(b, "weather", 1);
        add(b, "switch", 200);
        List<Ha.Entity> all = Ha.parse(b.append(']').toString());
        assertEquals(Ha.MAX_ENTITIES, listRows(all));
        Ha.Glance g = Ha.glance(all, Collections.emptyList());
        assertEquals(6, g.prices.size());
        assertEquals("weather.w0", g.weather.id);
    }

    @Test
    public void aChosenPriceBeyondTheOldCutoffIsKept() throws Exception {
        StringBuilder b = new StringBuilder("[");
        add(b, "price", 90);
        add(b, "switch", 3);
        List<String> ids = Arrays.asList("sensor.p89", "sensor.p88");
        List<Ha.Entity> all = Ha.parse(b.append(']').toString(), ids);
        Ha.Glance g = Ha.glance(all, ids);
        assertEquals(2, g.prices.size());
        assertEquals("sensor.p89", g.prices.get(0).id);
        assertEquals(3, listRows(all));
    }


    @Test
    public void addresses() {
        assertEquals("http://192.168.1.10:8123", Ha.normalizeUrl(" 192.168.1.10:8123/ "));
        assertEquals("https://ha.example.com", Ha.normalizeUrl("https://ha.example.com//"));
        assertTrue(Ha.validUrl("http://192.168.1.10:8123"));
        assertTrue(Ha.validUrl("https://abc.ui.nabu.casa"));
        assertFalse(Ha.validUrl("http://"));
        assertFalse(Ha.validUrl("http://a b"));
    }

    @Test
    public void problems() {
        assertTrue(Ha.problem(TestWords.EN, 401).contains("token"));
        assertTrue(Ha.problem(TestWords.EN, 0).contains("Can't reach"));
        assertTrue(Ha.problem(TestWords.EN, 404).contains("isn't"));
    }
}
