package dev.mpauwels.releases;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The posters, from the servers' own picture store, kept in the app's cache folder. */
final class Posters {
    private final File dir;
    // shortcut: every poster that was shown stays in memory (about 40 KB each); use an LruCache if a library of thousands scrolls by
    private final Map<String, Bitmap> shown = new ConcurrentHashMap<>();

    Posters(Context context) {
        dir = new File(context.getCacheDir(), "posters");
    }

    /** The poster when this run of the app has loaded it before, else null. Does not block. */
    Bitmap shown(Config.Server server, boolean film, int mediaId) {
        return shown.get(name(server.url, film, mediaId));
    }

    /** Blocking: call it off the main thread. Null when the server has no poster for this title. */
    Bitmap load(Config.Server server, boolean film, int mediaId) {
        Bitmap bitmap = read(server, film, mediaId);
        if (bitmap != null) shown.put(name(server.url, film, mediaId), bitmap);
        return bitmap;
    }

    /** The server's address is hashed in, so a poster cached for one library is not shown for another; the key is not part of it. */
    static String name(String serverUrl, boolean film, int mediaId) {
        return Integer.toHexString(serverUrl.hashCode()) + (film ? "-film-" : "-series-") + mediaId + ".jpg";
    }

    /** Writes next to the final name and renames, so an interrupted write never leaves a partial poster. */
    static void store(File file, byte[] data) throws IOException {
        File part = new File(file.getParentFile(), file.getName() + ".part");
        try {
            Files.write(part.toPath(), data);
            if (!part.renameTo(file)) {
                file.delete();
                if (!part.renameTo(file)) throw new IOException("Cannot rename " + part + " to " + file);
            }
        } finally {
            part.delete();
        }
    }

    private Bitmap read(Config.Server server, boolean film, int mediaId) {
        File file = new File(dir, name(server.url, film, mediaId));
        // Half of the 250 px the server sends: a row draws the poster 40 dp wide.
        BitmapFactory.Options half = new BitmapFactory.Options();
        half.inSampleSize = 2;
        // shortcut: a cached poster that decodes is never asked again; clear the app's cache for a new one, add an age check if that annoys
        if (file.isFile()) {
            Bitmap cached = BitmapFactory.decodeFile(file.getPath(), half);
            if (cached != null) return cached;
            file.delete();
        }
        Http.Reply reply = Http.get(server.url + "/api/v3/mediacover/" + mediaId + "/poster-250.jpg", server.key);
        if (!reply.ok()) return null;
        Bitmap bitmap = BitmapFactory.decodeByteArray(reply.data, 0, reply.data.length, half);
        if (bitmap != null && (dir.isDirectory() || dir.mkdirs())) {
            try {
                store(file, reply.data);
            } catch (IOException e) {
                // A full disk or an interrupted write leaves no poster file, so it is asked again next time.
            }
        }
        return bitmap;
    }
}
