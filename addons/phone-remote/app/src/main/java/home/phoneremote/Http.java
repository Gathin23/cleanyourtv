package home.phoneremote;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** One HTTP/1.1 request, read with hard limits. Anything unusual is refused rather than guessed at. */
final class Http {
    static final int MAX_LINE = 4096, MAX_HEADERS = 40, MAX_BODY = 4096;

    static final class Bad extends IOException {
        Bad(String m) { super(m); }
    }

    String method, path;
    final Map<String, String> headers = new HashMap<>();
    byte[] body = new byte[0];

    /** Null when the client closed the connection between requests. */
    static Http read(InputStream in) throws IOException {
        String line = line(in, true);
        if (line == null) return null;
        String[] p = line.split(" ");
        if (p.length != 3 || !p[2].equals("HTTP/1.1")) throw new Bad("request line");
        Http h = new Http();
        h.method = p[0];
        int q = p[1].indexOf('?');
        h.path = q < 0 ? p[1] : p[1].substring(0, q);
        for (int n = 0; ; n++) {
            line = line(in, false);
            if (line.isEmpty()) break;
            if (n >= MAX_HEADERS) throw new Bad("headers");
            int c = line.indexOf(':');
            if (c <= 0) throw new Bad("header");
            String k = line.substring(0, c).toLowerCase(Locale.ROOT);
            if (h.headers.put(k, line.substring(c + 1).trim()) != null
                    && (k.equals("host") || k.equals("content-length"))) throw new Bad("repeated " + k);
        }
        if (h.headers.containsKey("transfer-encoding")) throw new Bad("transfer-encoding");
        String len = h.headers.get("content-length");
        if (len != null) {
            if (!len.matches("[0-9]{1,5}")) throw new Bad("length");
            int n = Integer.parseInt(len);
            if (n > MAX_BODY) throw new Bad("body");
            h.body = new byte[n];
            for (int at = 0; at < n; ) {
                int r = in.read(h.body, at, n - at);
                if (r < 0) throw new Bad("short body");
                at += r;
            }
        }
        return h;
    }

    private static String line(InputStream in, boolean mayEnd) throws IOException {
        StringBuilder s = new StringBuilder();
        for (int c; (c = in.read()) >= 0; ) {
            if (c == '\n') {
                int n = s.length();
                if (n > 0 && s.charAt(n - 1) == '\r') s.setLength(n - 1);
                return s.toString();
            }
            if (s.length() >= MAX_LINE) throw new Bad("line");
            s.append((char) c);
        }
        if (mayEnd && s.length() == 0) return null;
        throw new Bad("end");
    }

    String cookie(String name) {
        String all = headers.get("cookie");
        if (all == null) return null;
        for (String c : all.split(";")) {
            c = c.trim();
            if (c.startsWith(name + "=")) return c.substring(name.length() + 1);
        }
        return null;
    }
}
