package com.jainpanchang.tv;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * Offline Jain (Digambar) panchang: the tithi at sunrise (udaya tithi), the lunar month
 * (purnimant as in north Indian Jain calendars, or amanta as in Gujarat), Ashtami/Chaturdashi
 * parv days and the main Digambar festivals. Sun and Moon positions come from a truncated Meeus
 * series; tithi end times land within a few minutes of printed panchangs. No network.
 */
final class JainPanchang {
    private JainPanchang() {}

    /** The home-screen line. */
    static final class Day {
        final String text;
        final boolean special; // parv day, eve of one, or festival: drawn in saffron
        String kalyanak;       // second line, today only (no eve reminder)
        Day(String text, boolean special) { this.text = text; this.special = special; }
    }

    /** Everything known about one date. */
    static final class Info {
        int y, m, d;              // civil date (m 0-based)
        int month;                // lunar month 0 = Chaitra
        boolean shukla, adhik;
        int t;                    // tithi within the paksha, 1..15 (15 = Purnima / Amavasya)
        String monthName, tithiName, name; // name = "मार्गशीर्ष शुक्ल प्रतिपदा"
        String festival;          // or null
        String kalyanak;          // Tirthankara kalyanaks today, or null
        boolean parv;             // Ashtami or Chaturdashi
        long tithiEnd;            // epoch millis when this tithi ends
        String nextTithi;
        String nakshatra;
        double sunrise, sunset;   // local hours
        double phase;             // Moon-Sun elongation at sunrise, degrees (0 new, 180 full)
        int vns, vs;              // Vira Nirvana and Vikram samvat years

        boolean special() { return parv || festival != null || kalyanak != null; }
        String shortTithi() { return (shukla ? "शु. " : "कृ. ") + tithiName; }
    }

    static final String[] MONTHS = {"चैत्र", "वैशाख", "ज्येष्ठ", "आषाढ़", "श्रावण", "भाद्रपद",
            "आश्विन", "कार्तिक", "मार्गशीर्ष", "पौष", "माघ", "फाल्गुन"};
    static final String[] CIVIL_MONTHS = {"जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई",
            "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"};
    static final String[] WEEKDAYS = {"रविवार", "सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार"};
    private static final String[] TITHIS = {"प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी", "षष्ठी",
            "सप्तमी", "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा"};
    private static final String[] DASLAKSHAN = {"उत्तम क्षमा", "उत्तम मार्दव", "उत्तम आर्जव", "उत्तम शौच",
            "उत्तम सत्य", "उत्तम संयम", "उत्तम तप", "उत्तम त्याग", "उत्तम आकिंचन्य", "उत्तम ब्रह्मचर्य"};
    private static final String[] NAKSHATRAS = {"अश्विनी", "भरणी", "कृत्तिका", "रोहिणी", "मृगशिरा", "आर्द्रा",
            "पुनर्वसु", "पुष्य", "आश्लेषा", "मघा", "पूर्वा फाल्गुनी", "उत्तरा फाल्गुनी", "हस्त", "चित्रा", "स्वाति",
            "विशाखा", "अनुराधा", "ज्येष्ठा", "मूल", "पूर्वाषाढ़ा", "उत्तराषाढ़ा", "श्रवण", "धनिष्ठा", "शतभिषा",
            "पूर्वाभाद्रपद", "उत्तराभाद्रपद", "रेवती"};

    // Panch kalyanak tithis (purnimant months, 0 = Chaitra). Sources: the chart on
    // jinvanisangrah.com and Wikipedia "Panch Kalyanaka". "-" = already a festival below
    // (Mahavir janma and moksha, Parshvanath moksha), so it is not repeated.
    private static final String[] TIRTHANKARAS = {"आदिनाथ", "अजितनाथ", "संभवनाथ", "अभिनंदननाथ", "सुमतिनाथ",
            "पद्मप्रभ", "सुपार्श्वनाथ", "चंद्रप्रभ", "पुष्पदंत", "शीतलनाथ", "श्रेयांसनाथ", "वासुपूज्य", "विमलनाथ",
            "अनंतनाथ", "धर्मनाथ", "शांतिनाथ", "कुंथुनाथ", "अरहनाथ", "मल्लिनाथ", "मुनिसुव्रतनाथ", "नमिनाथ",
            "नेमिनाथ", "पार्श्वनाथ", "महावीर"};
    private static final String[] KALYANAK = {"गर्भ", "जन्म", "तप", "ज्ञान", "मोक्ष"};
    private static final String[] KALYANAK_TITHIS = { // garbha janma tap gyan moksha
        "3K2 0K9 0K9 11K11 10K14", "2K15 10S10 10S10 9S11 0S5", "11S8 7S15 8S15 7K4 0S6",
        "1S6 10S12 10S12 9S14 1S6", "4S2 0S11 1S9 0S11 0S11", "10K6 7K13 7K13 0S15 11K4",
        "5S6 2S12 2S12 11K6 11K7", "0K5 9K11 9K11 11K7 11S7", "11K9 8S1 8S1 7S2 5S8",
        "0K8 10K12 10K12 9K14 6S8", "2K6 11K11 11K11 10K15 4S15", "3K6 11K14 11K14 10S2 5S14",
        "2K10 10S4 10S4 10S6 3K6", "7K1 2K12 2K12 0K15 0K15", "1S8 10S13 10S13 9S15 2S4",
        "5K7 2K14 2K14 9S10 2K14", "4K10 1S1 1S1 0S3 1S1", "11S3 8S14 8S10 7S12 0K15",
        "0S1 8S11 8S11 9K2 11S5", "4K2 1K10 1K10 1K9 11K12", "6K2 3K10 3K10 8S11 1K14",
        "7S6 4S6 4S6 6S1 3S7", "1K2 9K11 9K11 0K4 -", "3S6 - 8K10 1S10 -",
    };
    private static Map<Integer, String> kalyanakIndex;

    /** "आदिनाथ जन्म-तप कल्याणक" style text for a purnimant month, paksha and tithi, or null. */
    private static String kalyanaks(int m, boolean shukla, int t) {
        if (kalyanakIndex == null) {
            Map<Integer, String> idx = new HashMap<>();
            for (int n = 0; n < KALYANAK_TITHIS.length; n++) {
                String[] cols = KALYANAK_TITHIS[n].split(" ");
                Map<Integer, StringBuilder> mine = new java.util.LinkedHashMap<>();
                for (int k = 0; k < 5; k++) {
                    String c = cols[k];
                    if (c.equals("-")) continue;
                    int at = c.indexOf('S') >= 0 ? c.indexOf('S') : c.indexOf('K');
                    int key = Integer.parseInt(c.substring(0, at)) * 100 + (c.charAt(at) == 'S' ? 0 : 50)
                            + Integer.parseInt(c.substring(at + 1));
                    StringBuilder sb = mine.get(key);
                    if (sb == null) mine.put(key, new StringBuilder(KALYANAK[k]));
                    else sb.append('-').append(KALYANAK[k]);
                }
                for (Map.Entry<Integer, StringBuilder> e : mine.entrySet()) {
                    String text = TIRTHANKARAS[n] + " " + e.getValue() + " कल्याणक";
                    String prev = idx.get(e.getKey());
                    idx.put(e.getKey(), prev == null ? text : prev + " · " + text);
                }
            }
            kalyanakIndex = idx;
        }
        return kalyanakIndex.get(m * 100 + (shukla ? 0 : 50) + t);
    }

    private static String tithiName(int tithi) { // 1..30
        return tithi == 30 ? "अमावस्या" : TITHIS[(tithi - 1) % 15];
    }

    /** Purnimant month index (0 = Chaitra), shukla?, tithi 1..15 within the paksha. */
    private static String festival(int m, boolean shukla, int t) {
        if (shukla) {
            if (m == 0 && t == 13) return "महावीर जन्म कल्याणक";
            if (m == 1 && t == 3) return "अक्षय तृतीया";
            if (m == 2 && t == 5) return "श्रुत पंचमी";
            if (m == 4 && t == 7) return "मोक्ष सप्तमी";
            if (m == 4 && t == 15) return "रक्षा बंधन";
            if (m == 5 && t >= 5 && t <= 14) {
                String s = "दसलक्षण पर्व · " + DASLAKSHAN[t - 5];
                if (t == 10) s += " · सुगंध दशमी";
                if (t == 14) s += " · अनंत चतुर्दशी";
                return s;
            }
            if ((m == 3 || m == 7 || m == 11) && t >= 8) return "अष्टाह्निका पर्व";
        } else {
            if (m == 4 && t == 1) return "वीर शासन जयंती";
            if (m == 6 && t == 1) return "क्षमावाणी";
        }
        return null;
    }

    // ------------------------------------------------------------------ public

    private static final Map<String, Info> cache = new HashMap<>();

    static synchronized Info info(Calendar day, double lat, double lon, boolean amanta) {
        String key = day.get(Calendar.YEAR) + "-" + day.get(Calendar.DAY_OF_YEAR) + "-" + lat + "-" + lon + "-" + amanta;
        Info cached = cache.get(key);
        if (cached != null) return cached;
        if (cache.size() > 400) cache.clear();
        Info i = compute(day, lat, lon, amanta);
        cache.put(key, i);
        return i;
    }

    /** Home-screen line: today, or on the eve of Ashtami/Chaturdashi/a festival "कल अष्टमी". */
    static Day line(Calendar now, double lat, double lon, boolean amanta) {
        Day d = mainLine(now, lat, lon, amanta);
        d.kalyanak = info(now, lat, lon, amanta).kalyanak;
        return d;
    }

    private static Day mainLine(Calendar now, double lat, double lon, boolean amanta) {
        Info i = info(now, lat, lon, amanta);
        if (i.festival != null) return new Day(i.name + "  ·  " + i.festival, true);
        if (i.parv) return new Day(i.name + "  ·  पर्व", true);
        Calendar next = (Calendar) now.clone();
        next.add(Calendar.DATE, 1);
        Info n = info(next, lat, lon, amanta);
        if (n.parv || n.festival != null) { // kalyanaks get no day-before reminder
            String what = n.festival != null ? n.festival : n.tithiName;
            return new Day(i.monthName + (i.shukla ? " शुक्ल" : " कृष्ण") + "  ·  कल " + what, true);
        }
        return new Day(i.name, false);
    }

    // ------------------------------------------------------------------ the day

    private static double tz(Calendar c) {
        return TimeZone.getDefault().getOffset(c.getTimeInMillis()) / 3600000.0;
    }

    private static Info compute(Calendar day, double lat, double lon, boolean amanta) {
        Info i = new Info();
        double tz = tz(day);
        i.y = day.get(Calendar.YEAR);
        i.m = day.get(Calendar.MONTH);
        i.d = day.get(Calendar.DAY_OF_MONTH);
        int mo = i.m + 1;
        i.sunrise = sunEvent(i.y, mo, i.d, lat, lon, tz, true);
        i.sunset = sunEvent(i.y, mo, i.d, lat, lon, tz, false);
        double jd = julian(i.y, mo, i.d, i.sunrise, tz);
        double e = elong(jd);
        i.phase = e;
        int tithi = (int) (e / 12) + 1; // 1..30
        double nm = newMoonBefore(jd);
        int rashi = rashi(nm);
        i.adhik = rashi(newMoonBefore(nm + 35)) == rashi; // two new moons in one sign
        int am = (rashi + 1) % 12; // amanta month
        i.shukla = tithi <= 15;
        i.t = i.shukla ? tithi : tithi - 15;
        int purnimant = i.shukla ? am : (am + 1) % 12;
        i.month = amanta ? am : purnimant;
        i.monthName = (i.adhik ? "अधिक " : "") + MONTHS[i.month];
        i.tithiName = tithiName(tithi);
        i.name = i.monthName + (i.shukla ? " शुक्ल " : " कृष्ण ") + i.tithiName;
        i.parv = i.t == 8 || i.t == 14;

        // Festivals and kalyanaks are keyed by the purnimant month, whatever the display. A tithi
        // that spans two sunrises counts on the first day; one that no sunrise sees (kshaya) is
        // kept on the day it falls in.
        Calendar prevDay = (Calendar) day.clone();
        prevDay.add(Calendar.DATE, -1);
        int py = prevDay.get(Calendar.YEAR), pm = prevDay.get(Calendar.MONTH) + 1, pd = prevDay.get(Calendar.DAY_OF_MONTH);
        int prevTithi = (int) (elong(julian(py, pm, pd, sunEvent(py, pm, pd, lat, lon, tz, true), tz)) / 12) + 1;
        String fest = null, kal = null;
        if (!i.adhik) {
            String multi = festival(purnimant, i.shukla, i.t);
            if (multi != null && multi.contains("पर्व")) fest = multi;
            for (int x = prevTithi % 30 + 1, steps = 0; prevTithi != tithi && steps < 3; x = x % 30 + 1, steps++) {
                int amX = x > tithi ? (am + 11) % 12 : am; // a skipped amavasya belongs to the month before
                boolean sh = x <= 15;
                int pmX = sh ? amX : (amX + 1) % 12, tx = sh ? x : x - 15;
                String f = festival(pmX, sh, tx);
                if (fest == null && f != null && !f.contains("पर्व")) fest = f;
                String k = kalyanaks(pmX, sh, tx);
                if (k != null) kal = kal == null ? k : kal + " · " + k;
                if (x == tithi) break;
            }
        }
        i.kalyanak = kal;
        // Diwali goes by the evening: the day Kartik amavasya holds at dusk.
        if (isDiwali(i.y, mo, i.d, tz)) fest = "महावीर निर्वाण · दीपावली";
        else {
            Calendar prev = (Calendar) day.clone();
            prev.add(Calendar.DATE, -1);
            if (isDiwali(prev.get(Calendar.YEAR), prev.get(Calendar.MONTH) + 1, prev.get(Calendar.DAY_OF_MONTH), tz)) {
                fest = "गौतम गणधर केवलज्ञान · वीर निर्वाण संवत् आरंभ";
            }
        }
        i.festival = fest;

        // When this tithi ends.
        double target = Math.floor(e / 12) * 12 + 12, t = jd;
        for (int k = 0; k < 8; k++) {
            double diff = target - elong(t);
            if (diff > 180) diff -= 360;
            if (diff < -180) diff += 360;
            t += diff / 12.19;
        }
        i.tithiEnd = Math.round((t - 2440587.5) * 86400000.0);
        i.nextTithi = tithiName(tithi % 30 + 1);

        double moonSid = mod(lons(jd)[1] - ayanamsa(jd));
        i.nakshatra = NAKSHATRAS[(int) (moonSid / (360.0 / 27))];

        // Years. Vira Nirvana samvat turns the day after Diwali; Vikram samvat at Chaitra shukla 1
        // (north) or Kartik shukla 1 (Gujarat, with amanta months).
        boolean afterDiwali = i.m >= 9 && am >= 7 && am <= 9;
        i.vns = i.y + (afterDiwali ? 527 : 526);
        if (amanta) i.vs = i.y + (afterDiwali ? 57 : 56);
        else i.vs = i.y + (i.m <= 3 && am >= 9 ? 56 : 57);
        return i;
    }

    /** Kartik amavasya at 7 pm, and not already at 7 pm the day before. */
    private static boolean isDiwali(int y, int mo, int d, double tz) {
        if (mo < 10 || mo > 11) return false;
        if (!kartikAmavasyaAt(julian(y, mo, d, 19, tz))) return false;
        return !kartikAmavasyaAt(julian(y, mo, d, 19, tz) - 1);
    }

    private static boolean kartikAmavasyaAt(double jd) {
        if ((int) (elong(jd) / 12) != 29) return false;
        // Amanta Ashwin (sun in Kanya at the month's new moon) = purnimant Kartik krishna.
        return (rashi(newMoonBefore(jd)) + 1) % 12 == 6;
    }

    // ------------------------------------------------------------------ astronomy

    private static final int[][] TERMS = { // D, M, M', F, coefficient (1e-6 degree)
        {0, 0, 1, 0, 6288774}, {2, 0, -1, 0, 1274027}, {2, 0, 0, 0, 658314}, {0, 0, 2, 0, 213618},
        {0, 1, 0, 0, -185116}, {0, 0, 0, 2, -114332}, {2, 0, -2, 0, 58793}, {2, -1, -1, 0, 57066},
        {2, 0, 1, 0, 53322}, {2, -1, 0, 0, 45758}, {0, 1, -1, 0, -40923}, {1, 0, 0, 0, -34720},
        {0, 1, 1, 0, -30383}, {2, 0, 0, -2, 15327}, {0, 0, 1, 2, -12528}, {0, 0, 1, -2, 10980},
        {4, 0, -1, 0, 10675}, {0, 0, 3, 0, 10034}, {4, 0, -2, 0, 8548}, {2, 1, -1, 0, -7888},
        {2, 1, 0, 0, -6766}, {1, 0, -1, 0, -5163}, {1, 1, 0, 0, 4987}, {2, -1, 1, 0, 4036},
        {2, 0, 2, 0, 3994}, {4, 0, 0, 0, 3861}, {2, 0, -3, 0, 3665}, {0, 1, -2, 0, -2689},
        {2, 0, -1, 2, -2602}, {2, -1, -2, 0, 2390}, {1, 0, 1, 0, -2348}, {2, -2, 0, 0, 2236},
        {0, 1, 2, 0, -2120}, {0, 2, 0, 0, -2069},
    };

    /** {sun, moon} apparent ecliptic longitude in degrees (tropical). */
    private static double[] lons(double jd) {
        double T = (jd + 69 / 86400.0 - 2451545) / 36525;
        double lp = 218.3164477 + 481267.88123421 * T, D = 297.8501921 + 445267.1114034 * T;
        double M = 357.5291092 + 35999.0502909 * T, mp = 134.9633964 + 477198.8675055 * T;
        double F = 93.2720950 + 483202.0175233 * T, E = 1 - 0.002516 * T;
        double s = 0;
        for (int[] k : TERMS) {
            double e = Math.pow(E, Math.abs(k[1]));
            s += k[4] * e * Math.sin(Math.toRadians(k[0] * D + k[1] * M + k[2] * mp + k[3] * F));
        }
        double moon = mod(lp + s / 1e6);
        double mr = Math.toRadians(M);
        double sun = mod(280.46646 + 36000.76983 * T + (1.914602 - 0.004817 * T) * Math.sin(mr)
                + (0.019993 - 0.000101 * T) * Math.sin(2 * mr) + 0.000289 * Math.sin(3 * mr) - 0.00569);
        return new double[] {sun, moon};
    }

    private static double mod(double a) { a %= 360; return a < 0 ? a + 360 : a; }

    private static double elong(double jd) {
        double[] l = lons(jd);
        return mod(l[1] - l[0]);
    }

    private static double newMoonBefore(double jd) {
        double t = jd - elong(jd) / 12.19;
        for (int i = 0; i < 6; i++) {
            double e = elong(t);
            if (e > 180) e -= 360;
            t -= e / 12.19;
        }
        return t;
    }

    private static double ayanamsa(double jd) { // Lahiri
        return 23.853 + (jd - 2451545) / 365.25 * 0.013969;
    }

    /** Sidereal sign of the Sun, 0 = Mesha. */
    private static int rashi(double jd) {
        return (int) (mod(lons(jd)[0] - ayanamsa(jd)) / 30);
    }

    private static double julian(int y, int mo, int d, double hour, double tz) {
        int a = (14 - mo) / 12, yy = y + 4800 - a, mm = mo + 12 * a - 3;
        long jdn = d + (153 * mm + 2) / 5 + 365L * yy + yy / 4 - yy / 100 + yy / 400 - 32045;
        return jdn - 0.5 + (hour - tz) / 24;
    }

    /** Local sunrise or sunset, hours (NOAA-style approximation, about a minute). */
    private static double sunEvent(int y, int mo, int d, double lat, double lon, double tz, boolean rise) {
        double n = julian(y, mo, d, 12, tz) - 2451545;
        double g = Math.toRadians(357.529 + 0.98560028 * n), q = 280.459 + 0.98564736 * n;
        double L = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)), e = Math.toRadians(23.439);
        double dec = Math.asin(Math.sin(e) * Math.sin(L));
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(L), Math.cos(L)));
        double eqt = ((mod(q) - mod(ra)) + 540) % 360 - 180;
        double cosH = (Math.sin(Math.toRadians(-0.833)) - Math.sin(Math.toRadians(lat)) * Math.sin(dec))
                / (Math.cos(Math.toRadians(lat)) * Math.cos(dec));
        double ha = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cosH))));
        double noon = 12 - (lon - tz * 15) / 15 - eqt / 15;
        return rise ? noon - ha / 15 : noon + ha / 15;
    }
}
