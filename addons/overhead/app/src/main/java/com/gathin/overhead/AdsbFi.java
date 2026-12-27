package com.gathin.overhead;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * adsb.fi's open data API (personal, non-commercial use, at most one request a second, and the screen must cite
 * adsb.fi). One request per poll covers the whole screen: a circle through its corners.
 */
final class AdsbFi {
    private static final int MAX_JSON = 2 * 1024 * 1024;

    private AdsbFi() {}

    static String url(Frame f) {
        return String.format(Locale.ROOT, "https://opendata.adsb.fi/api/v3/lat/%.4f/lon/%.4f/dist/%d",
                f.lat, f.lon, (int) f.queryRadiusNm());
    }

    /** When the last request went out, for the whole process: a new session must not make it two in a second. */
    private static long lastRequestAt;

    static Poll fetch(Frame f, String userAgent) throws IOException, InterruptedException {
        synchronized (AdsbFi.class) {
            long wait = lastRequestAt + 1100 - android.os.SystemClock.elapsedRealtime();
            if (wait > 0) Thread.sleep(wait);
            lastRequestAt = android.os.SystemClock.elapsedRealtime();
        }
        byte[] b = Http.get(url(f), userAgent, "application/json", MAX_JSON);
        try {
            return parse(new String(b, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            throw new IOException("bad adsb.fi answer: " + e.getMessage());
        }
    }

    static Poll parse(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        double now = num(o, "now");
        if (Double.isNaN(now)) throw new JSONException("no now");
        // The v3 API gives milliseconds; readsb's own files give seconds. Accept both.
        if (now > 1e11) now /= 1000;
        JSONArray ac = o.optJSONArray("ac");
        if (ac == null) ac = o.optJSONArray("aircraft");
        List<Sample> list = new ArrayList<>(ac == null ? 0 : ac.length());
        if (ac == null) return new Poll(now, list);
        for (int i = 0; i < ac.length(); i++) {
            JSONObject a = ac.optJSONObject(i);
            if (a == null) continue;
            String type = str(a, "t");
            // Ground stations (towers) are listed as aircraft; and without a position there is nothing to draw.
            if ("TWR".equals(type)) continue;
            double lat = num(a, "lat"), lon = num(a, "lon");
            if (Double.isNaN(lat) || Double.isNaN(lon)) continue;
            Sample s = new Sample();
            s.hex = str(a, "hex").toLowerCase(Locale.ROOT);
            if (s.hex.isEmpty()) continue;
            s.callsign = str(a, "flight");
            s.reg = str(a, "r");
            s.type = type;
            s.desc = str(a, "desc");
            s.heli = Rotorcraft.is(str(a, "category"), type);
            s.lat = lat;
            s.lon = lon;
            Object baro = a.opt("alt_baro");
            if ("ground".equals(baro)) {
                s.ground = true;
                s.altFt = 0;
            } else {
                s.altFt = num(a, "alt_baro");
                if (Double.isNaN(s.altFt)) s.altFt = num(a, "alt_geom");
            }
            s.gsKt = num(a, "gs");
            s.trackDeg = num(a, "track");
            if (Double.isNaN(s.trackDeg)) s.trackDeg = num(a, "true_heading");
            s.vrFpm = num(a, "baro_rate");
            if (Double.isNaN(s.vrFpm)) s.vrFpm = num(a, "geom_rate");
            if (Double.isNaN(s.vrFpm)) s.vrFpm = 0;
            s.trackRate = num(a, "track_rate");
            double seen = num(a, "seen_pos");
            s.posTime = now - (Double.isNaN(seen) ? 0 : seen);
            list.add(s);
        }
        return new Poll(now, list);
    }

    /** A number, or NaN when missing or not a number (alt_baro is "ground" on the ground). */
    private static double num(JSONObject o, String key) {
        Object v = o.opt(key);
        return v instanceof Number ? ((Number) v).doubleValue() : Double.NaN;
    }

    private static String str(JSONObject o, String key) {
        Object v = o.opt(key);
        return v instanceof String ? ((String) v).trim() : "";
    }
}
