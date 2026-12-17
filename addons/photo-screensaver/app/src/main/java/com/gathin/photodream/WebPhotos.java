package com.gathin.photodream;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.util.JsonReader;
import android.util.JsonToken;
import android.view.Display;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The web photos option: Bing's photo of the day, kept in the app's own web/ folder next to pictures/, each with
 * a one-line credit beside it. A pool of up to POOL pictures: every new day's photo from Bing's own feed, and
 * past ones picked at random from the list the open-source Bing Wallpaper Archive publishes
 * (bing.npanuhin.me), which is refreshed once a week. Every picture is downloaded from bing.com itself, and
 * only pictures at least as large as the TV's panel are kept, so nothing on screen is an enlargement. Once the
 * pool is full, DAILY_SWAP pictures a day are traded for others from the list. Only called while the option is
 * on and the slideshow runs: nothing is fetched in the background.
 */
final class WebPhotos {
    /** Pictures kept on the TV, which is also the most Media.list shows from one folder. */
    static final int POOL = Media.MAX_FILES;
    /** Pictures traded for others from the archive once a day, when the pool is full. */
    static final int DAILY_SWAP = 10;
    private static final long FEED_EVERY_MS = 6 * 3_600_000L;
    private static final long SWAP_EVERY_MS = 24 * 3_600_000L;
    private static final long INDEX_EVERY_MS = 7 * 24 * 3_600_000L;
    private static final long FREE_SPACE_MIN = 512L * 1024 * 1024;
    /** The archive's list is about 5 MB; a reply far larger than that is not the list. */
    private static final long INDEX_MAX = 32L * 1024 * 1024;
    private static final int TIMEOUT_MS = 15_000;
    private static final String AGENT =
            "cleanyourtv-photo-screensaver (https://github.com/Gathin23/cleanyourtv; Android TV)";
    /** Past photos of the day of Bing's US edition, from https://github.com/npanuhin/Bing-Wallpaper-Archive. */
    static final String ARCHIVE = "https://bing.npanuhin.me/US/en.json";
    /** The archive's list as this app keeps it, one picture a line: name, address and credit, tab-separated. */
    private static final String INDEX_FILE = "bing-archive.txt";
    private static final String PREFIX = "bing-d";
    private static final int CREDIT_MAX = 160;
    /** Between the parts of a credit: a middle dot with a space either side. */
    static final String SEPARATOR = " · ";
    /**
     * Bing's own image server, and nothing else: whatever the archive's list says, it cannot send the TV to
     * another address.
     */
    private static final Pattern BING_IMAGE =
            Pattern.compile("https://(www\\.)?bing\\.com/th\\?id=OHR\\.[A-Za-z0-9_-]+_UHD\\.jpg");
    private static final Pattern NAME = Pattern.compile(PREFIX + "\\d{8}\\.jpg");

    /** Called on the worker thread for each picture as it lands in the folder. */
    interface Listener {
        void added(File picture);
    }

    private final File dir;
    private final File folder;
    private final SharedPreferences state;
    private final int minW;
    private final int minH;
    private final Random random = new Random();
    private volatile boolean stopped;

    WebPhotos(Context context, File dir, int minW, int minH) {
        this.dir = dir;
        folder = new File(dir, Media.WEB);
        state = context.getSharedPreferences("web_photos", Context.MODE_PRIVATE);
        this.minW = minW;
        this.minH = minH;
    }

    /** The pictures downloaded so far, by name. */
    static List<File> list(File dir) {
        return Media.list(new File(dir, Media.WEB));
    }

    /** The credit kept beside a web picture, or "" for any other file. */
    static String credit(File picture) {
        File note = note(picture);
        try {
            if (!note.isFile() || note.length() > 1024) return "";
            return new String(Files.readAllBytes(note.toPath()), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static File note(File picture) {
        String name = picture.getName();
        int dot = name.lastIndexOf('.');
        return new File(picture.getParentFile(), (dot < 0 ? name : name.substring(0, dot)) + ".txt");
    }

    /**
     * The panel's own size, the smallest picture worth keeping: on a 4K TV whose apps run at 1080p it is more
     * than the window's. The window's size when the TV does not say.
     */
    static int[] panel(Context context, DisplayMetrics window) {
        DisplayManager manager = context.getSystemService(DisplayManager.class);
        Display display = manager == null ? null : manager.getDisplay(Display.DEFAULT_DISPLAY);
        Display.Mode mode = display == null ? null : display.getMode();
        if (mode == null || mode.getPhysicalWidth() <= 0 || mode.getPhysicalHeight() <= 0) {
            return new int[]{window.widthPixels, window.heightPixels};
        }
        int w = mode.getPhysicalWidth(), h = mode.getPhysicalHeight();
        // A TV is wider than tall; a mode reported the other way round is the same panel.
        return w >= h ? new int[]{w, h} : new int[]{h, w};
    }

    void stop() {
        stopped = true;
    }

    /** Blocking: call it off the main thread. Offline, the pictures already in the folder keep showing. */
    void refresh(Listener listener) {
        if (!folder.isDirectory() && !folder.mkdirs()) return;
        // Unfinished downloads, and anything that is not a Bing picture or its credit.
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".part") || !file.getName().startsWith(PREFIX)) file.delete();
            }
        }
        try {
            feed(listener);
        } catch (IOException | JSONException | RuntimeException offline) {
            // Tried again the next time the slideshow starts.
        }
        try {
            fromArchive(listener);
        } catch (IOException | RuntimeException offline) {
            // Tried again the next time the slideshow starts.
        }
        // The feed's new days can take the pool past its size: the pictures downloaded longest ago go first.
        List<File> have = pictures();
        have.sort(Comparator.comparingLong(File::lastModified));
        for (int i = 0; i < have.size() - POOL; i++) remove(have.get(i));
    }

    /** The newest days from Bing's own feed, at most every six hours. */
    private void feed(Listener listener) throws IOException, JSONException {
        long now = System.currentTimeMillis();
        long age = now - state.getLong("bing_at", 0);
        if (!pictures().isEmpty() && age >= 0 && age < FEED_EVERY_MS) return;
        // The feed gives eight days a call; a second call a week back reaches the oldest it has.
        List<JSONObject> days = new ArrayList<>();
        for (int back : new int[]{0, 7}) {
            JSONArray images = new JSONObject(text("https://www.bing.com/HPImageArchive.aspx?format=js&idx="
                    + back + "&n=8&mkt=" + market(Locale.getDefault()))).getJSONArray("images");
            for (int i = 0; i < images.length(); i++) days.add(images.getJSONObject(i));
        }
        for (JSONObject day : days) {
            if (stopped || !room()) return;
            String date = day.optString("startdate");
            String base = day.optString("urlbase");
            if (!date.matches("\\d{8}") || !base.startsWith("/")) continue;
            String name = PREFIX + date + ".jpg";
            if (new File(folder, name).exists() || skipped(name)) continue;
            try {
                if (fetch(rendition("https://www.bing.com" + base + "_UHD.jpg", minW, minH), name,
                        bingCredit(day.optString("copyright")))) {
                    listener.added(new File(folder, name));
                }
            } catch (FileNotFoundException gone) {
                skip(name);
            }
        }
        state.edit().putLong("bing_at", now).apply();
    }

    /** Past photos at random: up to the pool's size, then DAILY_SWAP a day in place of the oldest. */
    private void fromArchive(Listener listener) throws IOException {
        long now = System.currentTimeMillis();
        int want = POOL - pictures().size();
        boolean swap = want <= 0 && Math.abs(now - state.getLong("swap_at", 0)) >= SWAP_EVERY_MS;
        if (swap) want = DAILY_SWAP;
        if (want <= 0) return;
        List<String[]> candidates = new ArrayList<>();
        for (String[] entry : archive()) {
            if (!new File(folder, entry[0]).exists() && !skipped(entry[0])) candidates.add(entry);
        }
        Collections.shuffle(candidates, random);
        int got = 0;
        for (String[] entry : candidates) {
            if (got >= want || stopped || !room()) break;
            try {
                if (fetch(rendition(entry[1], minW, minH), entry[0], entry[2])) {
                    got++;
                    listener.added(new File(folder, entry[0]));
                }
            } catch (FileNotFoundException gone) {
                skip(entry[0]);   // a picture Bing no longer serves
            }
        }
        if (got > 0) state.edit().putLong("swap_at", now).apply();
    }

    /** The archive's list: downloaded again once a week, else the copy kept from last time. */
    private List<String[]> archive() {
        File index = new File(dir, INDEX_FILE);
        long now = System.currentTimeMillis();
        long age = now - state.getLong("index_at", 0);
        if (!index.isFile() || age < 0 || age >= INDEX_EVERY_MS) {
            try {
                List<String[]> fresh = download();
                if (!fresh.isEmpty()) {
                    StringBuilder text = new StringBuilder();
                    for (String[] entry : fresh) text.append(toLine(entry)).append('\n');
                    File part = new File(dir, INDEX_FILE + ".part");
                    Files.write(part.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
                    if (part.renameTo(index)) state.edit().putLong("index_at", now).apply();
                    else part.delete();
                }
            } catch (IOException | RuntimeException offline) {
                // The copy from last time, if there is one.
            }
        }
        List<String[]> entries = new ArrayList<>();
        try {
            if (index.isFile()) {
                for (String line : new String(Files.readAllBytes(index.toPath()), StandardCharsets.UTF_8).split("\n")) {
                    String[] entry = fromLine(line);
                    if (entry != null) entries.add(entry);
                }
            }
        } catch (IOException ignored) {
            // No list: the feed alone.
        }
        return entries;
    }

    /** The archive's list, read as it streams in: about 6000 days, of which the 4K ones are kept. */
    private List<String[]> download() throws IOException {
        List<String[]> entries = new ArrayList<>();
        HttpURLConnection connection = open(ARCHIVE);
        try (JsonReader reader = new JsonReader(new InputStreamReader(
                new Limited(connection.getInputStream(), INDEX_MAX), StandardCharsets.UTF_8))) {
            reader.beginArray();
            while (reader.hasNext()) {
                if (stopped) throw new IOException("stopped");
                String date = null, url = null, title = null, copyright = null;
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (reader.peek() == JsonToken.NULL) {
                        reader.nextNull();
                        continue;
                    }
                    switch (key) {
                        case "date": date = reader.nextString(); break;
                        case "bing_url": url = reader.nextString(); break;
                        case "title": title = reader.nextString(); break;
                        case "copyright": copyright = reader.nextString(); break;
                        default: reader.skipValue();
                    }
                }
                reader.endObject();
                String[] entry = archiveEntry(date, url, title, copyright);
                if (entry != null) entries.add(entry);
            }
            reader.endArray();
        } finally {
            connection.disconnect();
        }
        return entries;
    }

    /**
     * Downloads one picture and keeps it only if it is at least the panel's size. False for a picture that
     * is too small or too big, which is then not asked for again; a picture the server does not have throws
     * FileNotFoundException, and a failed transfer another IOException, tried again another time.
     */
    private boolean fetch(String url, String name, String credit) throws IOException {
        File part = new File(folder, name + ".part");
        boolean tooBig = false;
        HttpURLConnection connection = open(url);
        try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(part)) {
            byte[] buffer = new byte[64 * 1024];
            long total = 0;
            for (int n; (n = in.read(buffer)) != -1; ) {
                if (stopped) throw new IOException("stopped");
                total += n;
                if (total > Media.IMAGE_MAX) {
                    tooBig = true;
                    break;
                }
                out.write(buffer, 0, n);
            }
        } catch (IOException failed) {
            part.delete();
            throw failed;
        } finally {
            connection.disconnect();
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(part.getPath(), bounds);
        if (tooBig || bounds.outWidth < minW || bounds.outHeight < minH) {
            part.delete();
            skip(name);
            return false;
        }
        File picture = new File(folder, name);
        String line = credit.length() > CREDIT_MAX ? credit.substring(0, CREDIT_MAX - 1).trim() + "…" : credit;
        Files.write(note(picture).toPath(), line.getBytes(StandardCharsets.UTF_8));
        if (!part.renameTo(picture)) {
            part.delete();
            return false;
        }
        return true;
    }

    private HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("User-Agent", AGENT);
        int code = connection.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            connection.disconnect();
            if (code == HttpURLConnection.HTTP_NOT_FOUND || code == HttpURLConnection.HTTP_GONE) {
                throw new FileNotFoundException(url);
            }
            throw new IOException("HTTP " + code);
        }
        return connection;
    }

    private String text(String url) throws IOException {
        HttpURLConnection connection = open(url);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) {
                out.write(buffer, 0, n);
                if (out.size() > 256 * 1024) throw new IOException("reply too large");
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            connection.disconnect();
        }
    }

    /** The Bing pictures in the folder, however many there are. */
    private List<File> pictures() {
        List<File> result = new ArrayList<>();
        File[] files = folder.listFiles((d, name) -> name.startsWith(PREFIX) && Media.image(name));
        if (files != null) Collections.addAll(result, files);
        return result;
    }

    private static void remove(File picture) {
        note(picture).delete();
        picture.delete();
    }

    private boolean room() {
        return folder.getUsableSpace() >= FREE_SPACE_MIN;
    }

    private boolean skipped(String name) {
        return state.getStringSet("skip", new HashSet<>()).contains(name);
    }

    /** A picture that does not fit this panel or is gone: not asked for again. */
    private void skip(String name) {
        Set<String> skip = new HashSet<>(state.getStringSet("skip", new HashSet<>()));
        skip.add(name);
        state.edit().putStringSet("skip", skip).apply();
    }

    /** Stops a reply that runs on past what the list can be. */
    private static final class Limited extends FilterInputStream {
        private long left;

        Limited(InputStream in, long limit) {
            super(in);
            left = limit;
        }

        @Override public int read() throws IOException {
            if (left <= 0) throw new IOException("reply too large");
            int b = super.read();
            if (b >= 0) left--;
            return b;
        }

        @Override public int read(byte[] buffer, int offset, int length) throws IOException {
            if (left <= 0) throw new IOException("reply too large");
            int n = super.read(buffer, offset, (int) Math.min(length, left));
            if (n > 0) left -= n;
            return n;
        }
    }

    /** Bing's market for the TV's language, as "en-US"; that one for a locale without a country. */
    static String market(Locale locale) {
        String language = locale.getLanguage(), country = locale.getCountry();
        return language.matches("[a-z]{2}") && country.matches("[A-Z]{2}") ? language + "-" + country : "en-US";
    }

    /** "Abraham Lake, Canada (© Name/Agency)" as "Abraham Lake, Canada · © Name/Agency". */
    static String bingCredit(String copyright) {
        String text = oneLine(copyright);
        int open = text.lastIndexOf(" (");
        if (open > 0 && text.endsWith(")")) {
            return text.substring(0, open) + SEPARATOR + text.substring(open + 2, text.length() - 1);
        }
        return text;
    }

    /**
     * One day of the archive's list as {file name, address, credit}, or null for a day that has no 4K
     * picture on bing.com (the archive's days before December 2023) or that is not shaped like one.
     */
    static String[] archiveEntry(String date, String url, String title, String copyright) {
        if (date == null || !date.matches("\\d{4}-\\d{2}-\\d{2}") || url == null || !BING_IMAGE.matcher(url).matches()) {
            return null;
        }
        String place = oneLine(title), by = oneLine(copyright);
        String credit = place.isEmpty() ? by : by.isEmpty() ? place : place + SEPARATOR + by;
        return new String[]{PREFIX + date.replace("-", "") + ".jpg", url, credit};
    }

    /** The address in the size the panel needs: 4K, or Bing's 1080p for a smaller panel. */
    static String rendition(String uhd, int minW, int minH) {
        return minW > 1920 || minH > 1080 ? uhd : uhd.replace("_UHD.jpg", "_1920x1080.jpg");
    }

    static String toLine(String[] entry) {
        return entry[0] + "\t" + entry[1] + "\t" + entry[2];
    }

    /** A line of the kept list back as {file name, address, credit}, checked again; null for anything else. */
    static String[] fromLine(String line) {
        String[] parts = line.split("\t", 3);
        if (parts.length != 3 || !NAME.matcher(parts[0]).matches() || !BING_IMAGE.matcher(parts[1]).matches()) {
            return null;
        }
        return parts;
    }

    /** Text on one line, without tabs, so it can sit in the kept list and under a picture. */
    private static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }
}
