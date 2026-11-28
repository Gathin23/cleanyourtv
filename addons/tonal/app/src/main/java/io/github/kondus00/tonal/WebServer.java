package io.github.kondus00.tonal;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The phone page on the home network: one HTML page and a small JSON API, every call checked against a random code
 * shown on the TV (in the QR code's address). HTTP on 8765 and HTTPS on 8766 (for the room calibration's
 * microphone), on the home network only; it runs while the phone page is switched on.
 *
 * Phones are tracked by a client id the page makes up, so the TV can list who is connected. A new code ends every
 * open page: its live stream gets a "revoked" event and the page says so instead of failing silently.
 */
final class WebServer {

    static final int PORT = 8765, TLS_PORT = 8766;
    /** A phone counts as connected while its live stream is open, or for this long after its last call. */
    private static final long SEEN_MS = 8000;
    private static WebServer instance;

    static synchronized WebServer get(Context ctx) {
        if (instance == null) instance = new WebServer(ctx.getApplicationContext());
        return instance;
    }

    /** One phone. */
    static final class Client {
        final String id; volatile String ip = "", device = ""; final long since = System.currentTimeMillis();
        volatile long lastSeen; final java.util.concurrent.atomic.AtomicInteger streams = new java.util.concurrent.atomic.AtomicInteger();
        Client(String id) { this.id = id; }
        boolean connected() { return streams.get() > 0 || System.currentTimeMillis() - lastSeen < SEEN_MS; }
    }

    private final Context ctx;
    private final SoundEngine engine;
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private ServerSocket server, tlsServer;
    private volatile boolean running;
    /** Bumped by a new code; live streams opened under an older one end with "revoked". */
    private volatile int generation;

    private WebServer(Context app) {
        ctx = app;
        engine = SoundEngine.get(app);
    }

    static String token(SoundEngine engine) {
        String t = engine.prefs.getString("token", null);
        if (t == null) t = makeToken(engine);
        return t;
    }

    private static String makeToken(SoundEngine engine) {
        String abc = "abcdefghjkmnpqrstuvwxyz23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(abc.charAt(r.nextInt(abc.length())));
        engine.prefs.edit().putString("token", sb.toString()).apply();
        return sb.toString();
    }

    /** A new code: every open page is told it no longer works, and the list of phones is cleared. */
    void newToken() {
        makeToken(engine);
        generation++;
        clients.clear();
    }

    /** Phones connected now, newest first. */
    List<Client> connected() {
        List<Client> list = new ArrayList<>();
        for (Client c : clients.values()) if (c.connected()) list.add(c);
        list.sort((a, b) -> Long.compare(b.since, a.since));
        return list;
    }

    /** The TV's address on the home network, or null. */
    static String address() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    synchronized void start() {
        if (running) return;
        running = true;
        new Thread(() -> {
            try (ServerSocket s = new ServerSocket(PORT)) {
                server = s;
                Log.i(SoundEngine.TAG, "phone page on port " + PORT);
                accept(s);
            } catch (Exception e) {
                if (running) Log.w(SoundEngine.TAG, "web server stopped", e);
            } finally {
                running = false;
            }
        }, "fx-web-accept").start();
        new Thread(() -> {
            try (ServerSocket s = Tls.serverSocket(TLS_PORT)) {
                tlsServer = s;
                Log.i(SoundEngine.TAG, "https page on port " + TLS_PORT + ", certificate " + Tls.fingerprint());
                accept(s);
            } catch (Exception e) {
                if (running) Log.w(SoundEngine.TAG, "https server stopped", e);
            }
        }, "fx-tls-accept").start();
    }

    private void accept(ServerSocket s) throws Exception {
        while (running) {
            Socket c = s.accept();
            new Thread(() -> handle(c), "fx-web").start();
        }
    }

    synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        try { if (tlsServer != null) tlsServer.close(); } catch (Exception ignored) { }
        server = null;
        tlsServer = null;
        clients.clear();
    }

    private void handle(Socket c) {
        try (Socket sock = c) {
            sock.setSoTimeout(15000);
            BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
            String line = in.readLine();
            if (line == null) return;
            String[] req = line.split(" ");
            if (req.length < 2) return;
            String agent = "";
            while ((line = in.readLine()) != null && !line.isEmpty()) {
                if (line.regionMatches(true, 0, "User-Agent:", 0, 11)) agent = line.substring(11).trim();
            }
            Uri uri = Uri.parse("http://tv" + req[1]);
            OutputStream out = sock.getOutputStream();
            String path = uri.getPath() == null ? "/" : uri.getPath();
            if (!token(engine).equals(uri.getQueryParameter("k"))) {
                send(out, 403, "text/plain; charset=utf-8", ctx.getString(R.string.web_revoked_title));
                return;
            }
            Client client = null;
            String id = uri.getQueryParameter("c");
            if (id != null && id.length() <= 40) {
                client = clients.computeIfAbsent(id, Client::new);
                client.lastSeen = System.currentTimeMillis();
                client.ip = sock.getInetAddress().getHostAddress();
                if (!agent.isEmpty()) client.device = device(agent);
            }
            switch (path) {
                case "/": send(out, 200, "text/html; charset=utf-8", page()); break;
                case "/api/strings": send(out, 200, "application/json", strings().toString()); break;
                case "/api/state": send(out, 200, "application/json", state().toString()); break;
                case "/api/set": set(uri); send(out, 200, "application/json", state().toString()); break;
                case "/api/spectrum": stream(sock, out, client); break;
                case "/room": send(out, 200, "text/html; charset=utf-8", asset("room.html")); break;
                case "/fxtest": send(out, 200, "text/html; charset=utf-8", asset("fxtest.html")); break;
                case "/api/test/start": {
                    boolean ok = SelfTest.start(ctx);
                    JSONObject o = new JSONObject();
                    o.put("ok", ok);
                    o.put("lead", SelfTest.LEAD_MS);
                    o.put("step", SelfTest.STEP_MS);
                    JSONArray st = new JSONArray();
                    for (String x : SelfTest.STEPS) st.put(x);
                    o.put("steps", st);
                    send(out, 200, "application/json", o.toString());
                    break;
                }
                case "/api/test/report":
                    Log.i(SelfTest.TAG, "phone: " + uri.getQueryParameter("r"));
                    send(out, 200, "application/json", "{}");
                    break;
                case "/api/room/noise":
                    RoomNoise.play(ctx, parse(uri.getQueryParameter("sec"), 7f));
                    send(out, 200, "application/json", "{}");
                    break;
                case "/api/room/state": send(out, 200, "application/json", roomState().toString()); break;
                case "/api/room/save": {
                    String[] parts = String.valueOf(uri.getQueryParameter("g")).split(",");
                    if (parts.length == SoundEngine.ROOM_BANDS) {
                        float[] g = new float[parts.length];
                        for (int i = 0; i < parts.length; i++) g[i] = parse(parts[i], 0f);
                        engine.setRoom(g);
                        Log.i(SoundEngine.TAG, "room correction saved from " + (client != null ? client.device : "?"));
                    }
                    send(out, 200, "application/json", roomState().toString());
                    break;
                }
                case "/api/room/on":
                    engine.setRoomOn("1".equals(uri.getQueryParameter("v")));
                    send(out, 200, "application/json", roomState().toString());
                    break;
                default: send(out, 404, "text/plain", "not found");
            }
        } catch (Exception ignored) {
        }
    }

    /** A short device name from the browser's User-Agent: "iPhone", "Pixel 8", "Windows" and so on. */
    static String device(String ua) {
        if (ua.contains("iPhone")) return "iPhone";
        if (ua.contains("iPad")) return "iPad";
        int a = ua.indexOf("Android");
        if (a >= 0) {
            int semi = ua.indexOf(';', a), end = ua.indexOf(')', a);
            if (semi > 0 && end > semi) {
                String model = ua.substring(semi + 1, end).trim();
                int build = model.indexOf(" Build");
                if (build > 0) model = model.substring(0, build);
                if (!model.isEmpty() && !model.equals("K")) return model;
            }
            return "Android";
        }
        if (ua.contains("Macintosh")) return "Mac";
        if (ua.contains("Windows")) return "Windows";
        if (ua.contains("Linux")) return "Linux";
        return "?";
    }

    private void set(Uri u) {
        String v;
        if ((v = u.getQueryParameter("enabled")) != null) engine.setEnabled("1".equals(v));
        if ((v = u.getQueryParameter("preset")) != null) engine.setManual(v);
        if ((v = u.getQueryParameter("band")) != null) {
            engine.setBand(Integer.parseInt(v), Integer.parseInt(u.getQueryParameter("gain")));
        }
        if ((v = u.getQueryParameter("leveling")) != null) engine.setLeveling("1".equals(v));
        if ((v = u.getQueryParameter("loudness")) != null) engine.setLoudnessLevel(Integer.parseInt(v));
        if ((v = u.getQueryParameter("bypass")) != null) engine.setBypass("1".equals(v));
        if ((v = u.getQueryParameter("voice")) != null) engine.setVoice("1".equals(v));
        if ((v = u.getQueryParameter("punch")) != null) engine.setPunch("1".equals(v));
        if ((v = u.getQueryParameter("night")) != null) engine.setNightSchedule("1".equals(v));
        if (u.getQueryParameter("from") != null) {
            engine.setNightHours(Integer.parseInt(u.getQueryParameter("from")), Integer.parseInt(u.getQueryParameter("to")));
        }
        if ((v = u.getQueryParameter("cycle")) != null) engine.setInCycle(v, "1".equals(u.getQueryParameter("in")));
    }

    private JSONObject state() throws Exception {
        JSONObject o = new JSONObject();
        String[] eff = engine.effective();
        o.put("enabled", engine.enabled());
        o.put("preset", engine.manual());
        o.put("effective", eff[0]);
        o.put("why", eff[1]);
        o.put("leveling", engine.leveling());
        o.put("night", engine.nightSchedule());
        o.put("from", engine.nightFrom());
        o.put("to", engine.nightTo());
        o.put("output", engine.output());
        o.put("outputName", FxActivity.outputName(ctx, engine.output()));
        o.put("loudness", engine.loudnessLevel());
        o.put("bypass", engine.bypass());
        o.put("voice", engine.voice());
        o.put("punch", engine.punch());
        o.put("lang", Locale.getDefault().toLanguageTag());
        o.put("strings", strings());
        JSONArray centres = new JSONArray();
        for (int c : SoundEngine.CENTRES) centres.put(c);
        o.put("centres", centres);
        JSONArray presets = new JSONArray();
        for (String id : SoundEngine.allIds()) {
            JSONObject p = new JSONObject();
            p.put("id", id);
            p.put("name", SoundEngine.name(ctx, id));
            p.put("cycle", engine.inCycle(id));
            JSONArray g = new JSONArray();
            for (int x : engine.gains(id)) g.put(x);
            p.put("gains", g);
            presets.put(p);
        }
        o.put("presets", presets);
        return o;
    }

    private static float parse(String s, float fallback) {
        try { return Float.parseFloat(s); } catch (Exception e) { return fallback; }
    }

    private JSONObject roomState() throws Exception {
        JSONObject o = new JSONObject();
        o.put("on", engine.roomOn());
        o.put("has", engine.hasRoom());
        o.put("playing", RoomNoise.playing());
        JSONArray c = new JSONArray(), g = new JSONArray();
        float[] r = engine.room();
        for (int i = 0; i < SoundEngine.ROOM_BANDS; i++) { c.put(SoundEngine.ROOM_CENTRES[i]); g.put(r[i]); }
        o.put("centres", c);
        o.put("gains", g);
        o.put("strings", strings());
        return o;
    }

    /** The page's words in the TV's language, from the same resources as the TV screen. */
    private JSONObject strings() throws Exception {
        JSONObject s = new JSONObject();
        int[][] keys = {
                {R.string.app_name}, {R.string.effects_on}, {R.string.effects_off}, {R.string.mode_label},
                {R.string.state_on}, {R.string.state_off}, {R.string.status_off}, {R.string.note},
                {R.string.web_connecting}, {R.string.web_automatic}, {R.string.toggle_level},
                {R.string.web_night_schedule}, {R.string.web_why_night}, {R.string.web_revoked_title},
                {R.string.web_revoked_body}, {R.string.web_no_connection}, {R.string.web_spectrum},
                {R.string.room_title}, {R.string.room_link}, {R.string.room_intro}, {R.string.room_positions},
                {R.string.room_start}, {R.string.room_pos_center}, {R.string.room_pos_left},
                {R.string.room_pos_right}, {R.string.room_hold}, {R.string.room_measure}, {R.string.room_quiet},
                {R.string.room_listening}, {R.string.room_too_quiet}, {R.string.room_noisy}, {R.string.room_done_one},
                {R.string.room_result}, {R.string.room_legend_measured}, {R.string.room_legend_target},
                {R.string.room_legend_after}, {R.string.room_save}, {R.string.room_again}, {R.string.room_saved},
                {R.string.room_note}, {R.string.toggle_loudness}, {R.string.web_compare_hold}, {R.string.web_cycle},
                {R.string.loud_light}, {R.string.loud_medium}, {R.string.loud_strong}, {R.string.toggle_voice},
                {R.string.toggle_punch},
        };
        for (int[] k : keys) s.put(ctx.getResources().getResourceEntryName(k[0]), ctx.getString(k[0]));
        return s;
    }

    /** Server-sent events: the spectrum about 20 times a second, until the phone leaves or the code changes. */
    private void stream(Socket sock, OutputStream out, Client client) throws Exception {
        sock.setSoTimeout(0);
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nCache-Control: no-cache\r\n"
                + "Connection: keep-alive\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
        int gen = generation;
        Spectrum.Listener keep = b -> { };
        Spectrum.get().add(keep);
        if (client != null) client.streams.incrementAndGet();
        try {
            while (running) {
                if (gen != generation) {
                    out.write("event: revoked\ndata: 1\n\n".getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    return;
                }
                float[] b = Spectrum.get().latest();
                StringBuilder sb = new StringBuilder("data: ");
                for (int i = 0; i < b.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(Math.round(b[i] * 100));
                }
                sb.append("\n\n");
                out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
                out.flush();
                if (client != null) client.lastSeen = System.currentTimeMillis();
                Thread.sleep(50);
            }
        } finally {
            Spectrum.get().remove(keep);
            if (client != null) {
                if (client.streams.decrementAndGet() <= 0) client.lastSeen = 0;   // page closed: gone from the list at once
            }
        }
    }

    private static void send(OutputStream out, int code, String type, String body) throws Exception {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        String status = code == 200 ? "OK" : code == 403 ? "Forbidden" : "Not Found";
        out.write(("HTTP/1.1 " + code + " " + status + "\r\nContent-Type: " + type + "\r\nContent-Length: " + b.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(b);
        out.flush();
    }

    private String page() throws Exception { return asset("remote.html"); }

    private String asset(String name) throws Exception {
        try (InputStream in = ctx.getAssets().open(name)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8").replace("lang=\"en\"", "lang=\"" + Locale.getDefault().getLanguage() + "\"");
        }
    }
}
