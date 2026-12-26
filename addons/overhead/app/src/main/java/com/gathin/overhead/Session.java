package com.gathin.overhead;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;

/**
 * Everything that talks to the network, for one screen's worth of map, and only while it is on screen: the map
 * (Tiles, then MapPainter into a bitmap), the aircraft (adsb.fi every 4 s, slower after errors, by Backoff) and the
 * routes for the card (Routes). Each runs on its own background thread; {@link #stop} ends them all.
 */
final class Session {
    static final String USER_AGENT = "cleanyourtv-overhead/1.0";
    /** After a failed map load: wait this long, doubling to 10 min. */
    private static final long MAP_RETRY_MS = 30_000, MAP_RETRY_MAX_MS = 10 * 60_000;

    /** Called on the main thread with a finished map bitmap. */
    interface Listener {
        /** withMap is false for the plain background drawn before the map is in. */
        void onMapBitmap(Session session, Bitmap bitmap, Styles.Style style, boolean withMap);
    }

    final Frame frame;
    final Traffic traffic;
    private final File cacheDir;
    private final Listener listener;
    /** runway_airport when runway_info is on ("auto" or a code), null when it is off. */
    private final String runwayAirport;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private boolean afterMap;
    private Thread mapThread, pollThread, paintThread;
    private Routes routes;

    /** Every this many requests, a session away from home looks at home instead: about every half minute. */
    private static final int HOME_EVERY = 8;
    /** The chosen centre's frame while this session shows a busy place, else null. */
    private final Frame home;
    /** Whether the last look at home found something in the air there. */
    volatile boolean homeBusy;

    /** The map, once loaded. */
    volatile MapData map;
    /** Map download progress 0..100, -1 before the first report. */
    volatile int mapPercent = -1;
    /** When the next map attempt starts (elapsedRealtime ms), 0 while none failed. */
    volatile long mapRetryAt;
    /** Whether any poll has come back yet, whether the last one worked, and when the next one goes out. */
    volatile boolean polled, pollOk;
    volatile long pollRetryAt;

    private final Object paintLock = new Object();
    private Styles.Style paintStyle;
    private int paintWanted, paintDone;

    Session(Context context, Frame frame, String trail, String runwayAirport, Listener listener,
            Frame home) {
        this.frame = frame;
        this.home = home;
        this.traffic = new Traffic(frame, trail);
        this.runwayAirport = runwayAirport;
        this.cacheDir = context.getCacheDir();
        this.listener = listener;
    }

    /** afterMap: a session loading behind the one on screen, which asks for aircraft only once its map is in. */
    void start(Styles.Style style, boolean afterMap) {
        this.afterMap = afterMap;
        running = true;
        routes = new Routes(cacheDir, USER_AGENT);
        requestPaint(style);   // the background and grid at once, the map when it is in
        paintThread = thread("overhead-paint", this::paintLoop);
        mapThread = thread("overhead-map", this::mapLoop);
        pollThread = thread("overhead-poll", this::pollLoop);
    }

    void stop() {
        running = false;
        for (Thread t : new Thread[] {mapThread, pollThread, paintThread}) if (t != null) t.interrupt();
        synchronized (paintLock) {
            paintLock.notifyAll();
        }
        if (routes != null) routes.close();
        main.removeCallbacksAndMessages(null);
    }

    boolean running() {
        return running;
    }

    /**
     * A plausible route for the card, or null; never blocks. When this aircraft was just seen landing at or taking
     * off from the runway line's aerodrome, a route that says otherwise is not shown.
     */
    Route route(String callsign, String hex, double lat, double lon, double trackDeg, double mono) {
        Routes r = routes;
        if (!running || r == null || callsign == null || callsign.isEmpty()) return null;
        RunwayUse rw = traffic.runways();
        RunwayUse.Sign sign = rw == null ? null : rw.sign(hex, mono);
        if (sign == null) return r.peek(callsign, lat, lon, trackDeg);
        return r.peek(callsign, lat, lon, trackDeg,
                x -> sign.mode == RunwayUse.LANDING ? rw.is(x.toCode) : rw.is(x.fromCode));
    }

    /** Starts the route lookups for every aircraft on the screen (render thread; never blocks). */
    void prefetchRoutes() {
        Routes r = routes;
        if (!running || r == null) return;
        for (Track t : traffic.tracks()) {
            if (!t.gone && !t.callsign.isEmpty()) r.prefetch(t.callsign);
        }
    }

    /** The airline's name for the card, or ""; never blocks. */
    String airline(String callsign) {
        Routes r = routes;
        if (!running || r == null || callsign == null || callsign.isEmpty()) return "";
        return r.airline(callsign);
    }

    /** Draw the map again in this style (on the paint thread); the newest request wins. */
    void requestPaint(Styles.Style style) {
        synchronized (paintLock) {
            paintStyle = style;
            paintWanted++;
            paintLock.notifyAll();
        }
    }

    private void paintLoop() {
        while (running) {
            Styles.Style style;
            int wanted;
            synchronized (paintLock) {
                while (running && paintDone == paintWanted) {
                    try {
                        paintLock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (!running) return;
                style = paintStyle;
                wanted = paintWanted;
            }
            try {
                MapData data = map;
                Bitmap bmp = MapPainter.paint(data, style, frame.w, frame.h);
                main.post(() -> {
                    if (running) listener.onMapBitmap(this, bmp, style, data != null);
                });
            } catch (OutOfMemoryError | RuntimeException e) {
                // No bitmap this time: the screen keeps the plain background and the planes.
            }
            synchronized (paintLock) {
                paintDone = wanted;
            }
        }
    }

    private void mapLoop() {
        Tiles tiles = new Tiles(cacheDir, USER_AGENT);
        long wait = MAP_RETRY_MS;
        while (running) {
            try {
                MapData data = tiles.load(frame, p -> mapPercent = p, home == null);
                if (!running) return;
                map = data;
                mapRetryAt = 0;
                if (runwayAirport != null) traffic.setRunways(RunwayUse.create(data, frame, runwayAirport));
                Styles.Style style;
                synchronized (paintLock) {
                    style = paintStyle;
                }
                requestPaint(style);
                return;
            } catch (Throwable e) {
                // No network, a tile server error or a damaged cache: the background stays, try again later.
                mapRetryAt = SystemClock.elapsedRealtime() + wait;
                if (!sleep(wait)) return;
                wait = Math.min(wait * 2, MAP_RETRY_MAX_MS);
                mapPercent = -1;
            }
        }
    }

    private void pollLoop() {
        Backoff backoff = new Backoff();
        int polls = 0;
        while (running) {
            // Away from the screen (busy_places), no requests until the map is in: adsb.fi allows one a second
            // per address, and the session on screen is still asking.
            if (afterMap && map == null) {
                if (!sleep(200)) return;
                continue;
            }
            boolean ok = false;
            int code = 0;
            try {
                boolean lookHome = home != null && ++polls % HOME_EVERY == 0;
                Poll p = AdsbFi.fetch(lookHome ? home : frame, USER_AGENT);
                if (!running) return;
                if (lookHome) homeBusy = p.airborneOn(home) > 0;
                else traffic.ingest(p, SystemClock.elapsedRealtime() / 1000.0);
                ok = true;
            } catch (HttpStatus e) {
                code = e.code;
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                code = 0;   // no network, a timeout, a reply that is not JSON
            }
            long delay = backoff.next(ok, code);
            pollOk = ok;
            polled = true;
            pollRetryAt = SystemClock.elapsedRealtime() + delay;
            if (!sleep(delay)) return;
        }
    }

    /** Sleeps, false when the session stopped meanwhile. */
    private boolean sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            return false;
        }
        return running;
    }

    private static Thread thread(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        t.start();
        return t;
    }
}
