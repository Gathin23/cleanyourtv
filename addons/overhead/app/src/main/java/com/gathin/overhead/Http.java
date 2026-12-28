package com.gathin.overhead;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * Engine helper: one blocking GET with timeouts and a size cap, for the three data sources. Blocking, so call it
 * on a worker thread only. A non-200 answer throws {@link HttpStatus}.
 */
final class Http {
    static final int CONNECT_MS = 6_000;
    static final int READ_MS = 8_000;

    /** The seam the caches use, so tests can serve fixtures without a network. */
    interface Getter {
        byte[] get(String url, String accept, int maxBytes) throws IOException;
    }

    private Http() {}

    static Getter of(String userAgent) {
        return (url, accept, maxBytes) -> get(url, userAgent, accept, maxBytes);
    }

    static byte[] get(String url, String userAgent, String accept, int maxBytes) throws IOException {
        if (!url.startsWith("https://")) throw new IOException("only https");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(CONNECT_MS);
        c.setReadTimeout(READ_MS);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", userAgent);
        c.setRequestProperty("Accept", accept);
        // Asked for explicitly, so the answer is the same on the JVM and on Android (which would otherwise
        // unzip on its own); gunzipIfNeeded() handles both.
        c.setRequestProperty("Accept-Encoding", "gzip");
        try {
            int code = c.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new HttpStatus(code);
            try (InputStream in = c.getInputStream()) {
                return gunzipIfNeeded(readCapped(in, maxBytes), maxBytes);
            }
        } finally {
            c.disconnect();
        }
    }

    /**
     * Unzips gzip data (by its magic bytes, whatever the headers said); anything else is returned as it is.
     * Neither JSON nor a vector tile can start with 0x1f 0x8b, so the check is safe.
     */
    static byte[] gunzipIfNeeded(byte[] b, int maxBytes) throws IOException {
        if (b.length < 2 || (b[0] & 0xff) != 0x1f || (b[1] & 0xff) != 0x8b) return b;
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(b))) {
            return readCapped(in, maxBytes);
        }
    }

    static byte[] readCapped(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
        byte[] buf = new byte[16 * 1024];
        int total = 0;
        for (int n; (n = in.read(buf)) > 0; ) {
            total += n;
            if (total > maxBytes) throw new IOException("response over " + maxBytes + " bytes");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
