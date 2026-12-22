package io.github.kanishksachdeva.continuewatching;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Bounded, in-memory poster loader for recycled framework views. */
public final class PosterLoader {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int MAX_CACHE_KB = 8 * 1024;
    private static final int TARGET_WIDTH = 640;
    private static final int TARGET_HEIGHT = 360;
    private final Context context;
    private final ContentResolver resolver;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(MAX_CACHE_KB) {
        @Override protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };
    private final Map<ImageView, Future<?>> pending = new WeakHashMap<>();
    private volatile boolean stopped;

    public PosterLoader(Context context, int maxEntries) {
        this.context = context.getApplicationContext();
        this.resolver = this.context.getContentResolver();
    }

    public void load(final String uri, final ImageView target) {
        if (target == null) return;
        target.setTag(uri);
        if (uri == null || uri.trim().isEmpty() || stopped) {
            postResult(target, uri, null);
            return;
        }
        Bitmap cached;
        synchronized (cache) { cached = cache.get(uri); }
        if (cached != null) {
            postResult(target, uri, cached);
            return;
        }
        cancel(target);
        target.setTag(uri);
        Future<?> future = executor.submit(() -> {
            Bitmap bitmap = null;
            try {
                bitmap = loadBitmap(uri);
                if (bitmap != null) synchronized (cache) { cache.put(uri, bitmap); }
            } catch (Exception ignored) {
                // The caller receives a null result and keeps its placeholder.
            }
            postResult(target, uri, bitmap);
        });
        synchronized (pending) { pending.put(target, future); }
    }

    public void cancel(ImageView target) {
        if (target == null) return;
        Future<?> future;
        synchronized (pending) { future = pending.remove(target); }
        if (future != null) future.cancel(true);
        target.setTag(null);
    }

    public void shutdown() {
        stopped = true;
        synchronized (pending) {
            for (Future<?> future : pending.values()) future.cancel(true);
            pending.clear();
        }
        executor.shutdownNow();
        synchronized (cache) { cache.evictAll(); }
    }

    private void postResult(ImageView target, String uri, Bitmap bitmap) {
        main.post(() -> {
            if (stopped || target.getTag() != uri && (uri == null || !uri.equals(target.getTag()))) return;
            synchronized (pending) { pending.remove(target); }
            if (bitmap != null) target.setImageBitmap(bitmap);
        });
    }

    private Bitmap loadBitmap(String uri) throws IOException {
        Uri parsed = Uri.parse(uri);
        String scheme = parsed.getScheme();
        if (scheme == null) throw new IOException("unsupported scheme");
        byte[] bytes;
        if ("https".equalsIgnoreCase(scheme)) {
            bytes = fetchHttps(new URL(parsed.toString()), 0);
        } else if ("content".equalsIgnoreCase(scheme)) {
            InputStream input = resolver.openInputStream(parsed);
            if (input == null) throw new IOException("unreadable content");
            try (InputStream in = input) { bytes = readBounded(in); }
        } else if ("android.resource".equalsIgnoreCase(scheme)) {
            try (InputStream in = openResource(parsed)) { bytes = readBounded(in); }
        } else {
            throw new IOException("unsupported scheme");
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("invalid image");
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight);
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        if (decoded == null) throw new IOException("invalid image");
        return downscaleCenterCrop(decoded, TARGET_WIDTH, TARGET_HEIGHT);
    }

    /**
     * Fetches an https image by connecting to an address that was checked for the request itself:
     * no second lookup happens after the check, so a hostname can't point at the local network
     * between the check and the connection. Certificate and hostname checks stay on.
     */
    private byte[] fetchHttps(URL url, int hop) throws IOException {
        if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IOException("unsafe URL");
        int port = url.getPort() == -1 ? 443 : url.getPort();
        if (port != 443) throw new IOException("unsafe URL");
        String host = url.getHost();
        if (host == null || host.isEmpty() || host.toLowerCase(Locale.ROOT).endsWith(".local")) {
            throw new IOException("unsafe URL");
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new IOException("lookup failed", e);
        }
        if (addresses.length == 0) throw new IOException("lookup failed");
        for (InetAddress address : addresses) {
            if (isPrivate(address)) throw new IOException("unsafe URL");
        }
        Socket raw = new Socket();
        SSLSocket tls = null;
        try {
            boolean connected = false;
            for (InetAddress address : addresses) {
                try {
                    raw.connect(new InetSocketAddress(address, port), 5000);
                    connected = true;
                    break;
                } catch (IOException retry) {
                    raw = new Socket();
                }
            }
            if (!connected) throw new IOException("connect failed");
            raw.setSoTimeout(10000);
            tls = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                    .createSocket(raw, host, port, true);
            SSLParameters params = tls.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            tls.setSSLParameters(params);
            tls.startHandshake();

            String path = url.getFile();
            if (path == null || path.isEmpty()) path = "/";
            String request = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: " + host + "\r\n"
                    + "User-Agent: ContinueWatching/0.1\r\n"
                    + "Accept: image/*\r\n"
                    + "Accept-Encoding: identity\r\n"
                    + "Connection: close\r\n\r\n";
            OutputStream output = tls.getOutputStream();
            output.write(request.getBytes(StandardCharsets.US_ASCII));
            output.flush();

            BufferedInputStream input = new BufferedInputStream(tls.getInputStream());
            String statusLine = readLine(input, 512);
            if (statusLine == null) throw new IOException("bad response");
            String[] parts = statusLine.split(" ");
            if (parts.length < 2) throw new IOException("bad response");
            int code;
            try {
                code = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                throw new IOException("bad response");
            }
            Map<String, String> headers = new HashMap<>();
            int headerChars = 0;
            while (true) {
                String line = readLine(input, 4096);
                if (line == null) break;
                headerChars += line.length();
                if (headerChars > 16384) throw new IOException("headers too large");
                if (line.isEmpty()) break;
                int colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                            line.substring(colon + 1).trim());
                }
            }
            if (code >= 300 && code < 400) {
                String location = headers.get("location");
                if (location == null || hop >= 3) throw new IOException("redirect limit");
                return fetchHttps(new URL(url, location), hop + 1);
            }
            if (code < 200 || code >= 300) throw new IOException("HTTP failure");
            String type = headers.get("content-type");
            if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("image/")) {
                throw new IOException("not an image");
            }
            String length = headers.get("content-length");
            if (length != null) {
                try {
                    if (Long.parseLong(length) > MAX_BYTES) throw new IOException("image too large");
                } catch (NumberFormatException ignored) { }
            }
            String encoding = headers.get("transfer-encoding");
            if (encoding != null && encoding.toLowerCase(Locale.ROOT).contains("chunked")) {
                return readChunked(input);
            }
            return readBounded(input);
        } finally {
            try { if (tls != null) tls.close(); else raw.close(); } catch (IOException ignored) { }
        }
    }

    private static String readLine(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b;
        while ((b = input.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') line.write(b);
            if (line.size() > limit) throw new IOException("line too long");
        }
        if (b == -1 && line.size() == 0) return null;
        return line.toString("US-ASCII");
    }

    private static byte[] readChunked(InputStream input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readLine(input, 64);
            if (sizeLine == null) throw new IOException("bad chunk");
            int semi = sizeLine.indexOf(';');
            if (semi >= 0) sizeLine = sizeLine.substring(0, semi);
            int size;
            try {
                size = Integer.parseInt(sizeLine.trim(), 16);
            } catch (NumberFormatException e) {
                throw new IOException("bad chunk");
            }
            if (size < 0) throw new IOException("bad chunk");
            if (size == 0) {
                while (true) {
                    String trailer = readLine(input, 4096);
                    if (trailer == null || trailer.isEmpty()) break;
                }
                return out.toByteArray();
            }
            if (out.size() + size > MAX_BYTES) throw new IOException("image too large");
            byte[] buffer = new byte[Math.min(8192, size)];
            int remaining = size;
            while (remaining > 0) {
                int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
                if (read == -1) throw new IOException("bad chunk");
                out.write(buffer, 0, read);
                remaining -= read;
            }
            readLine(input, 16);
        }
    }

    private InputStream openResource(Uri uri) throws IOException {
        try {
            Resources resources = context.getResources();
            String path = uri.getPath();
            int id = 0;
            if (path != null && path.length() > 1) {
                try {
                    id = Integer.parseInt(path.substring(1));
                } catch (NumberFormatException ignored) {
                    String[] parts = path.substring(1).split("/");
                    if (parts.length == 2) {
                        resources = context.getPackageManager()
                                .getResourcesForApplication(uri.getAuthority());
                        id = resources.getIdentifier(parts[1], parts[0], uri.getAuthority());
                    }
                }
            }
            if (id == 0) throw new IOException("invalid resource");
            return resources.openRawResource(id);
        } catch (Resources.NotFoundException | PackageManager.NameNotFoundException e) {
            throw new IOException("missing resource", e);
        }
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > MAX_BYTES) throw new IOException("image too large");
            out.write(buffer, 0, count);
        }
        return out.toByteArray();
    }

    private static int sampleSize(int width, int height) {
        int sample = 1;
        while (width / (sample * 2) >= TARGET_WIDTH && height / (sample * 2) >= TARGET_HEIGHT) sample *= 2;
        return sample;
    }

    private static Bitmap downscaleCenterCrop(Bitmap source, int width, int height) {
        float scale = Math.max((float) width / source.getWidth(), (float) height / source.getHeight());
        int scaledWidth = Math.max(1, Math.round(source.getWidth() * scale));
        int scaledHeight = Math.max(1, Math.round(source.getHeight() * scale));
        Bitmap scaled = Bitmap.createScaledBitmap(source, scaledWidth, scaledHeight, true);
        int left = Math.max(0, (scaledWidth - width) / 2);
        int top = Math.max(0, (scaledHeight - height) / 2);
        Bitmap result = Bitmap.createBitmap(scaled, left, top,
                Math.min(width, scaledWidth), Math.min(height, scaledHeight));
        if (scaled != source && scaled != result) scaled.recycle();
        if (result != source) source.recycle();
        return result;
    }

    private static boolean isPrivate(InetAddress address) {
        byte[] b = address.getAddress();
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isMulticastAddress() || address.isSiteLocalAddress()) return true;
        if (b.length == 4) {
            int first = b[0] & 255, second = b[1] & 255;
            if (first == 0) return true;
            if (first == 100 && second >= 64 && second <= 127) return true;
            return first == 198 && (second == 18 || second == 19);
        }
        if (b.length == 16) {
            // IPv4-mapped addresses (::ffff:a.b.c.d) are checked as IPv4.
            boolean mapped = true;
            for (int i = 0; i < 10; i++) if (b[i] != 0) { mapped = false; break; }
            if (mapped && (b[10] & 255) == 255 && (b[11] & 255) == 255) {
                try {
                    return isPrivate(InetAddress.getByAddress(
                            new byte[] { b[12], b[13], b[14], b[15] }));
                } catch (UnknownHostException ignored) { return true; }
            }
            return (b[0] & 0xfe) == 0xfc;
        }
        return true;
    }
}
