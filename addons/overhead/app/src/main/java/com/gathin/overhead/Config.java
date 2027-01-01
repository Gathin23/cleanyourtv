package com.gathin.overhead;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/**
 * The settings: settings.txt in the app's files dir, one {@code key=value} per line, # for comments.
 *
 * <pre>
 * lat=51.4700
 * lon=-0.4543
 * radius_km=20
 * style=radar
 * units=aviation
 * hud=rotate
 * centre_mark=auto
 * trail=short
 * clock_size=100
 * card_size=100
 * label_size=100
 * runway_info=off
 * runway_airport=auto
 * busy_places=off
 * auto_location=off
 * </pre>
 *
 * setup.sh writes it through FilesProvider, SettingsActivity on the TV. A missing file, a missing key or a value out
 * of range gives that key's default; lat and lon only count together. Pure Java, so the parsing is tested on the JVM.
 */
final class Config {
    static final String FILE = "settings.txt";

    /** An example location (London Heathrow); the real one is set on the TV, never committed. */
    static final double DEFAULT_LAT = 51.4700;
    static final double DEFAULT_LON = -0.4543;
    static final int DEFAULT_RADIUS_KM = 20;
    static final int MIN_RADIUS_KM = 5;
    static final int MAX_RADIUS_KM = 125;
    /** Web Mercator stops at about 85 degrees. */
    static final double MAX_LAT = 85;
    static final String[] STYLES = {"radar", "minimal", "dusk", "retro", "chart", "aurora"};
    static final String[] UNITS = {"aviation", "metric"};
    /** Where the card and clock may sit: all four corners in turn, or only top right and bottom left. */
    static final String[] HUDS = {"rotate", "diagonal"};
    /** The centre dot, its ring and the compass: only at an airport near the centre, always, or never. */
    static final String[] CENTRE_MARKS = {"auto", "on", "off"};
    /**
     * How much of each plane's path is drawn: about 90 s as before (short), the last so many seconds, the last so many
     * km of path, or all of it since the plane was first seen. See {@link Trail}.
     */
    static final String[] TRAILS = {"short", "30s", "60s", "120s", "300s", "2km", "5km", "10km", "20km", "40km", "full"};
    /** The runway-in-use line under the plane count. */
    static final String[] RUNWAY_INFOS = {"off", "on"};
    /** runway_airport: the aerodrome nearest the centre that has runways in the map; else an IATA or ICAO code. */
    static final String AUTO_AIRPORT = "auto";
    /** Visit busier places ({@link Places}) while nothing is in the air over the centre. */
    static final String[] BUSY_PLACES = {"off", "on"};
    /** Text sizes in percent of the built-in ones, for the clock, the card and the plane labels. */
    static final int[] SIZES = {100, 115, 130, 150, 175, 200};
    /** The radii SettingsActivity steps through; setup.sh takes any whole number from 5 to 125. */
    static final int[] RADII = {5, 10, 15, 20, 30, 40, 60, 80, 125};

    double lat = DEFAULT_LAT;
    double lon = DEFAULT_LON;
    int radiusKm = DEFAULT_RADIUS_KM;
    String style = STYLES[0];
    String units = UNITS[0];
    String hud = HUDS[0];
    String centreMark = CENTRE_MARKS[0];
    String trail = TRAILS[0];
    int clockSize = SIZES[0];
    int cardSize = SIZES[0];
    int labelSize = SIZES[0];
    String runwayInfo = RUNWAY_INFOS[0];
    String runwayAirport = AUTO_AIRPORT;
    boolean autoLocation;
    String busyPlaces = BUSY_PLACES[0];

    Config() {}

    Config(Config other) {
        lat = other.lat;
        lon = other.lon;
        radiusKm = other.radiusKm;
        style = other.style;
        units = other.units;
        hud = other.hud;
        centreMark = other.centreMark;
        trail = other.trail;
        clockSize = other.clockSize;
        cardSize = other.cardSize;
        labelSize = other.labelSize;
        runwayInfo = other.runwayInfo;
        runwayAirport = other.runwayAirport;
        busyPlaces = other.busyPlaces;
        autoLocation = other.autoLocation;
    }

    boolean metric() {
        return UNITS[1].equals(units);
    }

    int styleIndex() {
        return index(STYLES, style);
    }

    /** The settings in a settings.txt text; null (no file) gives the defaults. */
    static Config parse(String text) {
        Config c = new Config();
        if (text == null) return c;
        Double lat = null, lon = null;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String key = line.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(eq + 1).trim();
            switch (key) {
                case "lat": lat = coordinate(value, MAX_LAT); break;
                case "lon": lon = coordinate(value, 180); break;
                case "radius_km": {
                    Integer r = radius(value);
                    if (r != null) c.radiusKm = r;
                    break;
                }
                case "style": {
                    String s = value.toLowerCase(Locale.ROOT);
                    if (index(STYLES, s) >= 0) c.style = STYLES[index(STYLES, s)];
                    break;
                }
                case "units": {
                    String u = value.toLowerCase(Locale.ROOT);
                    if (index(UNITS, u) >= 0) c.units = UNITS[index(UNITS, u)];
                    break;
                }
                case "hud": {
                    String h = value.toLowerCase(Locale.ROOT);
                    if (index(HUDS, h) >= 0) c.hud = HUDS[index(HUDS, h)];
                    break;
                }
                case "centre_mark": {
                    String m = value.toLowerCase(Locale.ROOT);
                    if (index(CENTRE_MARKS, m) >= 0) c.centreMark = CENTRE_MARKS[index(CENTRE_MARKS, m)];
                    break;
                }
                case "trail": {
                    String t = value.toLowerCase(Locale.ROOT);
                    if (index(TRAILS, t + "km") >= 0) t = t + "km";   // a bare number counts as km
                    if (index(TRAILS, t) >= 0) c.trail = TRAILS[index(TRAILS, t)];
                    break;
                }
                case "clock_size": c.clockSize = size(value, c.clockSize); break;
                case "card_size": c.cardSize = size(value, c.cardSize); break;
                case "label_size": c.labelSize = size(value, c.labelSize); break;
                case "runway_info": {
                    String r = value.toLowerCase(Locale.ROOT);
                    if (index(RUNWAY_INFOS, r) >= 0) c.runwayInfo = RUNWAY_INFOS[index(RUNWAY_INFOS, r)];
                    break;
                }
                case "runway_airport": {
                    String a = airport(value);
                    if (a != null) c.runwayAirport = a;
                    break;
                }
                case "auto_location": c.autoLocation = "on".equals(value); break;
                case "busy_places": {
                    String b = value.toLowerCase(Locale.ROOT);
                    if (index(BUSY_PLACES, b) >= 0) c.busyPlaces = BUSY_PLACES[index(BUSY_PLACES, b)];
                    break;
                }
                default: break;   // unknown keys are skipped, so an older app reads a newer file
            }
        }
        // Half a location is no location: a valid lat with a broken lon would put the map somewhere else.
        if (lat != null && lon != null) {
            c.lat = lat;
            c.lon = lon;
        }
        return c;
    }

    /** A decimal number of degrees within +-limit, or null. Accepts a comma as the decimal mark. */
    static Double coordinate(String value, double limit) {
        if (value == null) return null;
        String v = value.trim().replace(',', '.');
        if (v.isEmpty() || v.length() > 20) return null;
        for (int i = 0; i < v.length(); i++) {
            char ch = v.charAt(i);
            boolean ok = (ch >= '0' && ch <= '9') || ch == '.' || ((ch == '-' || ch == '+') && i == 0);
            if (!ok) return null;   // no exponents, no NaN or Infinity, no hex
        }
        try {
            double d = Double.parseDouble(v);
            return Double.isNaN(d) || Math.abs(d) > limit ? null : d;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A whole number of km from 5 to 125, or null. */
    static Integer radius(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.isEmpty() || v.length() > 4) return null;
        for (int i = 0; i < v.length(); i++) if (v.charAt(i) < '0' || v.charAt(i) > '9') return null;
        int r = Integer.parseInt(v);
        return r < MIN_RADIUS_KM || r > MAX_RADIUS_KM ? null : r;
    }

    /**
     * A runway_airport value: "auto" (also for an empty value), or an IATA (3 letters) or ICAO (4 letters) code in
     * upper case; null for anything else.
     */
    static String airport(String value) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty() || AUTO_AIRPORT.equalsIgnoreCase(v)) return AUTO_AIRPORT;
        if (v.length() < 3 || v.length() > 4) return null;
        for (int i = 0; i < v.length(); i++) {
            char ch = v.charAt(i);
            if (!((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z'))) return null;
        }
        return v.toUpperCase(Locale.ROOT);
    }

    boolean runwayInfoOn() {
        return RUNWAY_INFOS[1].equals(runwayInfo);
    }

    boolean busyPlacesOn() {
        return BUSY_PLACES[1].equals(busyPlaces);
    }

    static String nextBusyPlaces(String busy) {
        return BUSY_PLACES[1].equals(busy) ? BUSY_PLACES[0] : BUSY_PLACES[1];
    }

    /** One of {@link #SIZES}, else {@code fallback}. */
    static int size(String value, int fallback) {
        String v = value == null ? "" : value.trim();
        for (int choice : SIZES) if (String.valueOf(choice).equals(v)) return choice;
        return fallback;
    }

    /** The number in a trail value (30 in "30s", 5 in "5km"), or 0 for short, full or anything else. */
    static int trailNumber(String trail) {
        if (trail == null) return 0;
        int n = 0, i = 0;
        for (; i < trail.length() && i < 4 && trail.charAt(i) >= '0' && trail.charAt(i) <= '9'; i++) {
            n = n * 10 + trail.charAt(i) - '0';
        }
        String unit = trail.substring(i);
        return i > 0 && (unit.equals("s") || unit.equals("km")) ? n : 0;
    }

    /** The settings.txt text for these settings. */
    String text() {
        return "lat=" + degrees(lat) + "\n"
                + "lon=" + degrees(lon) + "\n"
                + "radius_km=" + radiusKm + "\n"
                + "style=" + style + "\n"
                + "units=" + units + "\n"
                + "hud=" + hud + "\n"
                + "centre_mark=" + centreMark + "\n"
                + "trail=" + trail + "\n"
                + "clock_size=" + clockSize + "\n"
                + "card_size=" + cardSize + "\n"
                + "label_size=" + labelSize + "\n"
                + "runway_info=" + runwayInfo + "\n"
                + "runway_airport=" + runwayAirport + "\n"
                + "busy_places=" + busyPlaces + "\n"
                + "auto_location=" + (autoLocation ? "on" : "off") + "\n";
    }

    /** Degrees with at most 6 decimals (about 10 cm), at least 4, never in exponent form. */
    static String degrees(double d) {
        BigDecimal b = BigDecimal.valueOf(d).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
        if (b.scale() < 4) b = b.setScale(4, RoundingMode.UNNECESSARY);
        return b.toPlainString();
    }

    /** The style {@code step} places after this one (negative goes back), round. */
    static String stepStyle(String style, int step) {
        int i = Math.max(0, index(STYLES, style));
        int n = STYLES.length;
        return STYLES[((i + step) % n + n) % n];
    }

    /** The next radius choice after {@code km}, round to the first. */
    static int nextRadius(int km) {
        for (int choice : RADII) if (choice > km) return choice;
        return RADII[0];
    }

    static String nextUnits(String units) {
        return UNITS[1].equals(units) ? UNITS[0] : UNITS[1];
    }

    static String nextHud(String hud) {
        return HUDS[1].equals(hud) ? HUDS[0] : HUDS[1];
    }

    /** The next centre mark choice (auto, on, off), round. */
    static String nextCentreMark(String mark) {
        return CENTRE_MARKS[(Math.max(0, index(CENTRE_MARKS, mark)) + 1) % CENTRE_MARKS.length];
    }

    static String nextRunwayInfo(String info) {
        return RUNWAY_INFOS[1].equals(info) ? RUNWAY_INFOS[0] : RUNWAY_INFOS[1];
    }

    /** The next trail choice, round. */
    static String nextTrail(String trail) {
        return TRAILS[(Math.max(0, index(TRAILS, trail)) + 1) % TRAILS.length];
    }

    /** The next text size after {@code percent}, round to the first. */
    static int nextSize(int percent) {
        for (int choice : SIZES) if (choice > percent) return choice;
        return SIZES[0];
    }

    /**
     * The corners (0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left) of the card, the clock and the attribution
     * in HUD slot {@code slot}. "rotate" turns through all four; "diagonal" swaps between top right and bottom left,
     * leaving top left and bottom right free, and keeps the attribution bottom right.
     */
    static int[] hudCorners(String hud, long slot) {
        if (HUDS[1].equals(hud)) return Math.floorMod(slot, 2L) == 0 ? new int[] {1, 3, 2} : new int[] {3, 1, 2};
        int card = (int) Math.floorMod(slot, 4L);
        int clock = (card + 2) % 4;
        int attr = 2;
        for (int c = 2; c < 4; c++) if (c != card && c != clock) { attr = c; break; }
        return new int[] {card, clock, attr};
    }

    /**
     * A text scale k (screen px per mockup px), made smaller if a w x h box (in mockup px; 0 = not checked) would not
     * fit maxW x maxH screen px: a large text size never pushes the clock or the card off the screen.
     */
    static float fit(float k, float w, float h, float maxW, float maxH) {
        if (w > 0 && w * k > maxW) k = maxW / w;
        if (h > 0 && h * k > maxH) k = maxH / h;
        return k;
    }

    /** The file a provider path names: only settings.txt, nothing else. */
    static String path(List<String> segments) {
        if (segments == null || segments.size() != 1) return null;
        return FILE.equals(segments.get(0)) ? FILE : null;
    }

    static Config load(File dir) {
        return parse(read(new File(dir, FILE)));
    }

    /** Writes the file whole: to a temporary file first, then renamed over the old one. */
    static boolean save(File dir, Config c) {
        File tmp = new File(dir, FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(c.text().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (IOException e) {
            tmp.delete();
            return false;
        }
        return tmp.renameTo(new File(dir, FILE));
    }

    /** A small text file, or null when it is missing or unreadable. */
    static String read(File file) {
        if (!file.isFile() || file.length() > 16 * 1024) return null;
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private static int index(String[] list, String value) {
        for (int i = 0; i < list.length; i++) if (list[i].equals(value)) return i;
        return -1;
    }
}
