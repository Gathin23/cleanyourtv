package home.phoneremote;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** HTTPS on the home network only. Every /api call but pairing needs a paired phone's cookie. */
final class Server extends Thread {
    static final int PORT = 8443;
    private static final String COOKIE = "__Host-remote";

    interface Actions {
        JSONObject state() throws JSONException;
        /** An HTTP status: 200 done, 400 bad request, 409 the TV can't do it now. */
        int act(String name, JSONObject arg, String from) throws JSONException;
    }

    private final Context context;
    private final Pairing pairing;
    private final Actions actions;
    private final String host;
    private final SSLSocketFactory tls;
    private final ServerSocket listen;
    private final ExecutorService pool = new ThreadPoolExecutor(0, 12, 20, TimeUnit.SECONDS, new SynchronousQueue<>());

    Server(Context c, Pairing p, Actions a) throws IOException, GeneralSecurityException {
        super("https");
        context = c;
        pairing = p;
        actions = a;
        host = Tls.host(c);
        tls = Tls.context(c).getSocketFactory();
        listen = new ServerSocket();
        listen.setReuseAddress(true);
        listen.bind(new InetSocketAddress(PORT), 16);
        setDaemon(true);
    }

    void close() {
        try { listen.close(); } catch (IOException ignored) { }
        pool.shutdownNow();
    }

    /** Private IPv4 only. The TV also has a public IPv6 address, which must not reach this server. */
    static boolean local(InetAddress a) {
        return a instanceof Inet4Address && (a.isSiteLocalAddress() || a.isLoopbackAddress());
    }

    @Override public void run() {
        while (!listen.isClosed()) {
            Socket s = null;
            try {
                s = listen.accept();
                if (!local(s.getInetAddress())) {
                    s.close();
                    continue;
                }
                Socket raw = s;
                pool.execute(() -> serve(raw));
            } catch (RejectedExecutionException e) {
                try { s.close(); } catch (IOException ignored) { }
            } catch (IOException e) {
                if (!listen.isClosed()) SystemClock.sleep(200);
            }
        }
    }

    private void serve(Socket raw) {
        try (Socket r = raw; SSLSocket s = (SSLSocket) tls.createSocket(r, null, r.getPort(), true)) {
            r.setTcpNoDelay(true);
            r.setSoTimeout(6000);
            s.setUseClientMode(false);
            s.setEnabledProtocols(new String[]{"TLSv1.2", "TLSv1.3"});
            s.startHandshake();
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            while (true) {
                r.setSoTimeout(25_000);
                Http q = Http.read(in);
                if (q == null) return;
                answer(q, out, raw.getInetAddress().getHostAddress());
            }
        } catch (IOException | RuntimeException e) {
            Log.d("PhoneRemote", "connection: " + e.getClass().getSimpleName());
        }
    }

    private void answer(Http q, OutputStream out, String from) throws IOException {
        String authority = q.headers.get("host");
        if (authority == null || !(authority.equals(host + ":" + PORT))) {
            reply(out, 421, "text/plain", new byte[0], null);
            return;
        }
        if (q.path.startsWith("/api/")) api(q, out, from);
        else if (q.method.equals("GET")) asset(q.path, out);
        else reply(out, 405, "text/plain", new byte[0], null);
    }

    private void api(Http q, OutputStream out, String from) throws IOException {
        String name = q.path.substring(5), token = q.cookie(COOKIE);
        try {
            if (q.method.equals("GET") && name.equals("state")) {
                boolean ok = pairing.allowed(token);
                JSONObject s = ok ? actions.state() : new JSONObject();
                json(out, 200, s.put("paired", ok), null);
                return;
            }
            // A page on another site can't send this: it has neither our origin nor, with SameSite, our cookie.
            if (!q.method.equals("POST") || !("https://" + host + ":" + PORT).equals(q.headers.get("origin"))
                    || !"application/json".equals(q.headers.get("content-type"))) {
                json(out, 403, new JSONObject(), null);
                return;
            }
            JSONObject arg = new JSONObject(new String(q.body, StandardCharsets.UTF_8));
            if (name.equals("pair")) {
                String t = pairing.pair(arg.optString("code"), SystemClock.elapsedRealtime());
                if (t == null) SystemClock.sleep(600);
                json(out, t == null ? 401 : 200, new JSONObject(), t == null ? null : cookie(t, 34_560_000));
                return;
            }
            if (!pairing.allowed(token)) {
                json(out, 401, new JSONObject(), null);
                return;
            }
            if (name.equals("unpair")) {
                pairing.forget(token);
                json(out, 200, new JSONObject(), cookie("", 0));
                return;
            }
            json(out, actions.act(name, arg, from), new JSONObject(), null);
        } catch (JSONException e) {
            json(out, 400, new JSONObject(), null);
        }
    }

    private static String cookie(String v, int age) {
        return COOKIE + "=" + v + "; Path=/; Max-Age=" + age + "; Secure; HttpOnly; SameSite=Strict";
    }

    private void asset(String path, OutputStream out) throws IOException {
        String name, type;
        switch (path) {
            case "/": name = "index.html"; type = "text/html; charset=utf-8"; break;
            case "/app.js": name = "app.js"; type = "text/javascript; charset=utf-8"; break;
            case "/app.css": name = "app.css"; type = "text/css; charset=utf-8"; break;
            case "/manifest.json": name = "manifest.json"; type = "application/manifest+json"; break;
            case "/icon.png": name = "icon.png"; type = "image/png"; break;
            default: reply(out, 404, "text/plain", new byte[0], null); return;
        }
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (InputStream in = context.getAssets().open("web/" + name)) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
        }
        reply(out, 200, type, b.toByteArray(), null);
    }

    private static void json(OutputStream out, int status, JSONObject o, String cookie) throws IOException {
        reply(out, status, "application/json", o.toString().getBytes(StandardCharsets.UTF_8), cookie);
    }

    private static void reply(OutputStream out, int status, String type, byte[] body, String cookie) throws IOException {
        String h = "HTTP/1.1 " + status + " " + (status == 200 ? "OK" : "No") + "\r\n"
                + "Content-Type: " + type + "\r\nContent-Length: " + body.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Content-Security-Policy: default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; "
                + "connect-src 'self'; manifest-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'\r\n"
                + "X-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n"
                + "Strict-Transport-Security: max-age=31536000\r\n"
                + (cookie == null ? "" : "Set-Cookie: " + cookie + "\r\n") + "\r\n";
        byte[] head = h.getBytes(StandardCharsets.US_ASCII), all = new byte[head.length + body.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(body, 0, all, head.length, body.length);
        out.write(all);
        out.flush();
    }
}
