package com.gathin.overhead;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Origin, destination and airline for the card, from adsbdb.com and hexdb.io. Both draw on community route lists
 * that are often stale (a callsign reused for another city years later) and each knows routes the other lacks, so
 * both are asked and the first route that fits what the aircraft is doing is shown: see {@link #plausible}. Wrong
 * information on screen is worse than none. The airline comes with adsbdb's route, or from its airline list by
 * the callsign's three-letter prefix.
 *
 * <p>{@link #peek} never blocks: it answers from memory and queues what it doesn't know. One daemon worker thread
 * reads the disk cache or asks the services, at most one request every 2 s. Answers, "no route" included, are kept
 * in memory (500, least recently used out) and on disk for 7 days.
 */
final class Routes {
    static final String API = "https://hexdb.io/api/v2/routes/";
    static final String ADSBDB = "https://api.adsbdb.com/v0/callsign/";
    static final String ADSBDB_AIRLINE = "https://api.adsbdb.com/v0/airline/";
    private static final Route[] NONE = {};
    /** An airline callsign: three letters, then the flight number starting with a digit. */
    private static final Pattern AIRLINE = Pattern.compile("([A-Z]{3})[0-9][A-Z0-9]*");
    static final long MAX_ROUTE_AGE_MS = 365L * 24 * 3600 * 1000;
    static final long CACHE_MS = 7L * 24 * 3600 * 1000;
    static final double DETOUR = 1.3, NEAR_KM = 60, HEADING_DEG = 75;
    private static final long GAP_MS = 2_000;
    /** After a failure (not a plain "unknown"), wait this long before asking for that callsign again. */
    private static final long RETRY_MS = 10 * 60_000;
    /** A refusal or a server error: let hexdb.io rest before the next request of any kind. */
    private static final long PAUSE_MS = 60_000;
    private static final int MEMORY = 500, MAX_QUEUED = 100;
    private static final int MAX_JSON = 256 * 1024;
    private static final int FILE_VERSION = 2;
    private static final Pattern CALLSIGN = Pattern.compile("[A-Z0-9]{2,8}");
    private static final double EARTH_KM = 6371;

    private static final class Cached {
        final Route[] routes; // adsbdb's first; empty: no route known
        final String airline; // "" when unknown
        final long expiresMs;

        Cached(Route[] routes, String airline, long expiresMs) {
            this.routes = routes;
            this.airline = airline;
            this.expiresMs = expiresMs;
        }
    }

    private final File dir;
    private final Http.Getter http;
    private final long gapMs;
    private final Map<String, Cached> memory = new LinkedHashMap<String, Cached>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
            return size() > MEMORY;
        }
    };
    /** Airline names by ICAO prefix, "" for one adsbdb doesn't know; worker thread only. */
    private final Map<String, String> airlines = new LinkedHashMap<String, String>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > MEMORY;
        }
    };
    private final LinkedBlockingDeque<String> queue = new LinkedBlockingDeque<>();
    private final Set<String> queued = ConcurrentHashMap.newKeySet();
    private final Thread worker;
    private volatile boolean closed;

    Routes(File cacheDir, String userAgent) {
        this(cacheDir, Http.of(userAgent), GAP_MS);
    }

    Routes(File cacheDir, Http.Getter http, long gapMs) {
        this.dir = new File(cacheDir, "routes");
        this.http = http;
        this.gapMs = gapMs;
        worker = new Thread(this::run, "overhead-routes");
        worker.setDaemon(true);
        worker.start();
    }

    /** A plausible known route for this aircraft right now, or null (unknown ones are looked up meanwhile). */
    Route peek(String callsign, double lat, double lon, double trackDeg) {
        return peek(callsign, lat, lon, trackDeg, null);
    }

    /** As above, skipping routes that fits (when given) rejects: one that contradicts what was seen locally. */
    Route peek(String callsign, double lat, double lon, double trackDeg, Predicate<Route> fits) {
        Cached e = lookup(callsign, true);
        if (e == null) return null;
        long now = System.currentTimeMillis();
        for (Route r : e.routes) {
            if (plausible(r, lat, lon, trackDeg, now) && (fits == null || fits.test(r))) return r;
        }
        return null;
    }

    /** The airline's name for this callsign, or "" (looked up meanwhile). */
    String airline(String callsign) {
        Cached e = lookup(callsign, true);
        return e == null ? "" : e.airline;
    }

    /**
     * Looks this callsign up in the background, unless it is known or already queued: called for every aircraft on
     * the screen, so its route is in by the time it gets the card. A route doesn't change in flight, so each callsign
     * is asked once (then kept CACHE_MS, in memory and on disk).
     */
    void prefetch(String callsign) {
        lookup(callsign, false);
    }

    /** urgent: the card's aircraft, asked before the prefetched ones. */
    private Cached lookup(String callsign, boolean urgent) {
        String cs = normalize(callsign);
        if (cs == null || closed) return null;
        Cached e;
        synchronized (memory) {
            e = memory.get(cs);
        }
        if (e == null || System.currentTimeMillis() >= e.expiresMs) {
            if (queued.size() < MAX_QUEUED && queued.add(cs)) {
                if (urgent) queue.offerFirst(cs); else queue.offer(cs);
            } else if (urgent && queue.peekFirst() != null && !cs.equals(queue.peekFirst()) && queue.remove(cs)) {
                queue.offerFirst(cs); // queued by a prefetch: move it to the front
            }
        }
        return e;
    }

    void close() {
        closed = true;
        worker.interrupt();
    }

    /**
     * Whether a route fits the aircraft: confirmed within a year; on the way (going via here is at most 30 %
     * longer than flying direct); and heading for the destination (within 75 deg). Near either airport (60 km)
     * aircraft circle, climb out and line up in any direction, so only the age counts there.
     */
    static boolean plausible(Route r, double lat, double lon, double trackDeg, long nowMs) {
        if (r == null || nowMs - r.updatedMs > MAX_ROUTE_AGE_MS) return false;
        if (Double.isNaN(r.fromLat) || Double.isNaN(r.fromLon) || Double.isNaN(r.toLat) || Double.isNaN(r.toLon)) return false;
        double dO = km(r.fromLat, r.fromLon, lat, lon), dD = km(lat, lon, r.toLat, r.toLon);
        if (dO < NEAR_KM || dD < NEAR_KM) return true;
        double direct = Math.max(km(r.fromLat, r.fromLon, r.toLat, r.toLon), 1);
        if ((dO + dD) / direct > DETOUR) return false;
        if (!Double.isNaN(trackDeg)) {
            double diff = Math.abs(Traffic.wrap180(bearing(lat, lon, r.toLat, r.toLon) - trackDeg));
            if (diff > HEADING_DEG) return false;
        }
        return true;
    }

    static double km(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = p2 - p1, dl = Math.toRadians(lon2 - lon1);
        double h = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return EARTH_KM * 2 * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    static double bearing(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2), dl = Math.toRadians(lon2 - lon1);
        double y = Math.sin(dl) * Math.cos(p2), x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    /** Upper case, no spaces, letters and digits only: safe in a URL and as a file name. */
    static String normalize(String callsign) {
        if (callsign == null) return null;
        String cs = callsign.trim().toUpperCase(Locale.ROOT);
        return CALLSIGN.matcher(cs).matches() ? cs : null;
    }

    /** hexdb.io's answer, or null when it has no usable route. */
    static Route parse(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        JSONObject from = o.optJSONObject("origin"), to = o.optJSONObject("destination");
        if (from == null || to == null) return null;
        double fLat = num(from, "latitude"), fLon = num(from, "longitude"), tLat = num(to, "latitude"), tLon = num(to, "longitude");
        if (Double.isNaN(fLat) || Double.isNaN(fLon) || Double.isNaN(tLat) || Double.isNaN(tLon)) return null;
        String fCode = code(from), tCode = code(to);
        if (fCode.isEmpty() || tCode.isEmpty()) return null;
        return new Route(fCode, from.optString("name", "").trim(), fLat, fLon,
                tCode, to.optString("name", "").trim(), tLat, tLon, time(o.opt("updated_at")));
    }

    /** adsbdb's answer for a callsign: [route or null, airline name or ""]; null when it knows nothing. */
    static Object[] parseAdsbdb(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        JSONObject res = o.optJSONObject("response");
        JSONObject fr = res == null ? null : res.optJSONObject("flightroute");
        if (fr == null) return null;
        JSONObject al = fr.optJSONObject("airline");
        String airline = al == null ? "" : clean(al.optString("name", ""));
        JSONObject from = fr.optJSONObject("origin"), to = fr.optJSONObject("destination");
        Route r = null;
        if (from != null && to != null) {
            double fLat = num(from, "latitude"), fLon = num(from, "longitude"), tLat = num(to, "latitude"), tLon = num(to, "longitude");
            String fCode = adsbdbCode(from), tCode = adsbdbCode(to);
            if (!Double.isNaN(fLat) && !Double.isNaN(fLon) && !Double.isNaN(tLat) && !Double.isNaN(tLon)
                    && !fCode.isEmpty() && !tCode.isEmpty()) {
                // adsbdb gives no date; it is the age of our own lookup, and the position checks still apply.
                r = new Route(fCode, clean(from.optString("name", "")), fLat, fLon,
                        tCode, clean(to.optString("name", "")), tLat, tLon, System.currentTimeMillis());
            }
        }
        return new Object[]{r, airline};
    }

    /** adsbdb's airline list for an ICAO prefix: the first name, or "". */
    static String parseAirline(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        org.json.JSONArray a = o.optJSONArray("response");
        if (a == null || a.length() == 0) return "";
        JSONObject first = a.optJSONObject(0);
        return first == null ? "" : clean(first.optString("name", ""));
    }

    /** The prefix of an airline callsign ("WZZ" of "WZZ2PJ"), or null for a registration or a short one. */
    static String airlinePrefix(String cs) {
        Matcher m = AIRLINE.matcher(cs);
        return m.matches() ? m.group(1) : null;
    }

    private static String adsbdbCode(JSONObject a) {
        String iata = clean(a.optString("iata_code", ""));
        return iata.isEmpty() ? clean(a.optString("icao_code", "")) : iata;
    }

    /** Trimmed, "null" as empty, and short: names from a service go on screen. */
    private static String clean(String s) {
        s = s == null ? "" : s.trim();
        if ("null".equals(s)) return "";
        return s.length() > 60 ? s.substring(0, 60) : s;
    }

    private static String code(JSONObject a) {
        String iata = a.optString("iata", "").trim();
        return iata.isEmpty() || "null".equals(iata) ? a.optString("icao", "").trim() : iata;
    }

    private static double num(JSONObject o, String key) {
        Object v = o.opt(key);
        return v instanceof Number ? ((Number) v).doubleValue() : Double.NaN;
    }

    /** ISO 8601 ("2026-11-29T10:00:00Z" or with an offset), or epoch seconds; 0 (so: stale) when unreadable. */
    static long time(Object v) {
        if (v instanceof Number) return (long) (((Number) v).doubleValue() * 1000);
        if (!(v instanceof String)) return 0;
        String s = ((String) v).trim();
        try {
            return Instant.parse(s).toEpochMilli();
        } catch (RuntimeException e) {
            try {
                return OffsetDateTime.parse(s).toInstant().toEpochMilli();
            } catch (RuntimeException e2) {
                return 0;
            }
        }
    }

    private void run() {
        pruneDisk();
        long last = 0;
        while (!closed) {
            String cs;
            try {
                cs = queue.take();
            } catch (InterruptedException e) {
                return;
            }
            try {
                long now = System.currentTimeMillis();
                File file = new File(dir, cs + ".bin");
                if (file.isFile() && now - file.lastModified() < CACHE_MS) {
                    try {
                        Object[] got = readFile(file);
                        remember(cs, (Route[]) got[0], (String) got[1], file.lastModified() + CACHE_MS);
                        continue;
                    } catch (IOException e) {
                        // Damaged: ask again below.
                    }
                }
                // adsbdb first: its answer is shown as soon as it is in, hexdb's is added after.
                last = pace(last);
                Route a = null;
                String airline = "";
                try {
                    Object[] got = parseAdsbdb(new String(http.get(ADSBDB + cs, "application/json", MAX_JSON), StandardCharsets.UTF_8));
                    if (got != null) {
                        a = (Route) got[0];
                        airline = (String) got[1];
                    }
                } catch (HttpStatus e) {
                    if (e.code != 404) throw e; // adsbdb doesn't know this callsign
                } catch (JSONException e) {
                    // nothing usable
                }
                String prefix = airlinePrefix(cs);
                if (airline.isEmpty() && prefix != null) {
                    String known = airlines.get(prefix);
                    if (known == null) {
                        last = pace(last);
                        try {
                            known = parseAirline(new String(http.get(ADSBDB_AIRLINE + prefix, "application/json", MAX_JSON), StandardCharsets.UTF_8));
                        } catch (HttpStatus e) {
                            if (e.code != 404) throw e;
                            known = "";
                        } catch (JSONException e) {
                            known = "";
                        }
                        airlines.put(prefix, known);
                    }
                    airline = known;
                }
                remember(cs, a == null ? NONE : new Route[]{a}, airline, System.currentTimeMillis() + RETRY_MS);
                last = pace(last);
                Route h;
                try {
                    h = parse(new String(http.get(API + cs, "application/json", MAX_JSON), StandardCharsets.UTF_8));
                } catch (HttpStatus e) {
                    if (e.code != 404) throw e;
                    h = null; // hexdb.io doesn't know this callsign
                } catch (JSONException e) {
                    h = null;
                }
                Route[] all = a != null && h != null ? new Route[]{a, h} : a != null ? new Route[]{a} : h != null ? new Route[]{h} : NONE;
                remember(cs, all, airline, last + CACHE_MS);
                writeFile(file, all, airline);
            } catch (InterruptedException e) {
                return;
            } catch (IOException e) {
                Cached had;
                synchronized (memory) {
                    had = memory.get(cs);
                }
                // Keep what adsbdb gave if hexdb failed; ask again later either way.
                remember(cs, had == null ? NONE : had.routes, had == null ? "" : had.airline, System.currentTimeMillis() + RETRY_MS);
                if (e instanceof HttpStatus) last = System.currentTimeMillis() + PAUSE_MS - gapMs;
            } finally {
                queued.remove(cs);
            }
        }
    }

    /** Waits out the gap since the previous request; returns the time of this one. */
    private long pace(long last) throws InterruptedException {
        long wait = last + gapMs - System.currentTimeMillis();
        if (wait > 0) Thread.sleep(wait);
        if (closed) throw new InterruptedException();
        return System.currentTimeMillis();
    }

    private void remember(String cs, Route[] routes, String airline, long expiresMs) {
        synchronized (memory) {
            memory.put(cs, new Cached(routes, airline, expiresMs));
        }
    }

    private static Object[] readFile(File file) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            if (in.readInt() != FILE_VERSION) throw new IOException("old route file");
            int n = in.readByte();
            if (n < 0 || n > 2) throw new IOException("bad route file");
            Route[] all = new Route[n];
            for (int i = 0; i < n; i++) {
                all[i] = new Route(in.readUTF(), in.readUTF(), in.readDouble(), in.readDouble(),
                        in.readUTF(), in.readUTF(), in.readDouble(), in.readDouble(), in.readLong());
            }
            return new Object[]{all, in.readUTF()};
        }
    }

    private void writeFile(File file, Route[] all, String airline) {
        if (!dir.isDirectory() && !dir.mkdirs()) return;
        File tmp = new File(file.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
            out.writeInt(FILE_VERSION);
            out.writeByte(all.length);
            for (Route r : all) {
                out.writeUTF(r.fromCode);
                out.writeUTF(r.fromName);
                out.writeDouble(r.fromLat);
                out.writeDouble(r.fromLon);
                out.writeUTF(r.toCode);
                out.writeUTF(r.toName);
                out.writeDouble(r.toLat);
                out.writeDouble(r.toLon);
                out.writeLong(r.updatedMs);
            }
            out.writeUTF(airline);
        } catch (IOException e) {
            tmp.delete();
            return;
        }
        if (!tmp.renameTo(file)) tmp.delete();
    }

    /** Old answers are deleted, so the folder stays at about a week's worth of callsigns. */
    private void pruneDisk() {
        File[] files = dir.listFiles();
        if (files == null) return;
        long now = System.currentTimeMillis();
        for (File f : files) if (now - f.lastModified() >= CACHE_MS) f.delete();
    }
}
