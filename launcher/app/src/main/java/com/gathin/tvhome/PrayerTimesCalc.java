package com.gathin.tvhome;

import java.util.Calendar;
import java.util.Locale;

/**
 * Pure Java offline astronomical prayer times calculator.
 * Supports configurable methods (MWL, ISNA, Egypt, Makkah, Karachi, Tehran, UK),
 * madhhab (Shafi standard / Hanafi), manual offsets, and high-latitude night-share fallbacks.
 */
public final class PrayerTimesCalc {

    public static final String[] NAMES = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    public static final int[] ICONS = {
            R.drawable.ic_fajr,
            R.drawable.ic_sunrise,
            R.drawable.ic_dhuhr,
            R.drawable.ic_asr,
            R.drawable.ic_maghrib,
            R.drawable.ic_isha
    };

    public static final class NextPrayer {
        public final int prayerIndex; // 0=Fajr, 2=Dhuhr, 3=Asr, 4=Maghrib, 5=Isha
        public final int prayerMinutes;
        public final int diffMinutes;
        public final boolean isTomorrow;
        public final int livePrayerIndex; // currently active prayer within 20 mins, or -1

        public NextPrayer(int prayerIndex, int prayerMinutes, int diffMinutes, boolean isTomorrow, int livePrayerIndex) {
            this.prayerIndex = prayerIndex;
            this.prayerMinutes = prayerMinutes;
            this.diffMinutes = diffMinutes;
            this.isTomorrow = isTomorrow;
            this.livePrayerIndex = livePrayerIndex;
        }
    }

    private PrayerTimesCalc() {}

    /**
     * Calculates prayer times for a given day and coordinates using default MWL and Shafi.
     */
    public static int[] calculate(Calendar cal, double lat, double lon) {
        return calculate(cal, lat, lon, "mwl", "shafi", 0);
    }

    /**
     * Calculates prayer times with specified method, madhhab, and minute offset.
     * Returns an array of 6 minutes from midnight [Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha].
     */
    public static int[] calculate(Calendar cal, double lat, double lon, String method, String madhhab, int offsetMinutes) {
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH) + 1;
        int day = cal.get(Calendar.DAY_OF_MONTH);

        double timezone = cal.getTimeZone().getOffset(cal.getTimeInMillis()) / 3600000.0;

        // Julian Date
        if (month <= 2) {
            year -= 1;
            month += 12;
        }
        double a = Math.floor(year / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        double jd = Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + b - 1524.5;

        // Equation of time & solar declination
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * sin(g) + 0.020 * sin(2 * g));
        double e = 23.439 - 0.00000036 * d;
        double ra = fixAngle(atan2(cos(e) * sin(l), cos(l))) / 15.0;
        double eqt = q / 15.0 - fixHour(ra);
        double decl = asin(sin(e) * sin(l));

        // Noon (Dhuhr)
        double noon = fixHour(12.0 + timezone - lon / 15.0 - eqt);

        // Sunrise and Sunset (standard refraction & sun radius = 0.833 deg)
        double riseAngle = sunAngleTime(0.833, lat, decl);
        double sunriseHour = Double.isNaN(riseAngle) ? fixHour(noon - 6.0) : fixHour(noon - riseAngle);
        double sunsetHour = Double.isNaN(riseAngle) ? fixHour(noon + 6.0) : fixHour(noon + riseAngle);

        // Method angles
        String m = method == null ? "mwl" : method.trim().toLowerCase(Locale.ROOT);
        double fajrAngle = 18.0;
        double ishaAngle = 17.0;
        boolean ishaFixedInterval = false;
        double ishaFixedMinutes = 90.0;

        if ("isna".equals(m)) {
            fajrAngle = 15.0;
            ishaAngle = 15.0;
        } else if ("egypt".equals(m)) {
            fajrAngle = 19.5;
            ishaAngle = 17.5;
        } else if ("makkah".equals(m) || "umm_al_qura".equals(m)) {
            fajrAngle = 18.5;
            ishaFixedInterval = true;
            ishaFixedMinutes = 90.0;
        } else if ("karachi".equals(m)) {
            fajrAngle = 18.0;
            ishaAngle = 18.0;
        } else if ("tehran".equals(m)) {
            fajrAngle = 17.7;
            ishaAngle = 14.0;
        } else if ("uk14".equals(m) || "unified".equals(m) || "uk".equals(m) || "newcastle".equals(m)) {
            fajrAngle = 14.1;
            ishaAngle = 15.0;
        }

        // Night duration for high-latitude night-share fallback
        double night = sunsetHour > sunriseHour ? (24.0 - (sunsetHour - sunriseHour)) : (sunriseHour - sunsetHour);
        if (night <= 0.0 || night >= 24.0) night = 12.0;

        // Fajr calculation
        double fajrAngleHour = sunAngleTime(fajrAngle, lat, decl);
        double fajrHour = Double.isNaN(fajrAngleHour)
                ? fixHour(sunriseHour - (night * (fajrAngle / 60.0)))
                : fixHour(noon - fajrAngleHour);

        // Isha calculation
        double ishaHour;
        if (ishaFixedInterval) {
            ishaHour = fixHour(sunsetHour + (ishaFixedMinutes / 60.0));
        } else {
            double ishaAngleHour = sunAngleTime(ishaAngle, lat, decl);
            ishaHour = Double.isNaN(ishaAngleHour)
                    ? fixHour(sunsetHour + (night * (ishaAngle / 60.0)))
                    : fixHour(noon + ishaAngleHour);
        }

        // Asr (Shafi / Standard: shadow factor = 1.0; Hanafi: shadow factor = 2.0)
        double shadowFactor = (madhhab != null && "hanafi".equalsIgnoreCase(madhhab.trim())) ? 2.0 : 1.0;
        double asrAngle = -arccot(shadowFactor + tan(Math.abs(lat - decl)));
        double asrAngleHour = sunAngleTime(asrAngle, lat, decl);
        double asrHour = Double.isNaN(asrAngleHour)
                ? fixHour(noon + (sunsetHour - noon) * 0.5)
                : fixHour(noon + asrAngleHour);

        int fajrMin = fixMinutes((int) Math.round(fajrHour * 60) + offsetMinutes);
        int sunriseMin = fixMinutes((int) Math.round(sunriseHour * 60) + offsetMinutes);
        int dhuhrMin = fixMinutes((int) Math.round(noon * 60) + offsetMinutes);
        int asrMin = fixMinutes((int) Math.round(asrHour * 60) + offsetMinutes);
        int maghribMin = fixMinutes((int) Math.round(sunsetHour * 60) + offsetMinutes);
        int ishaMin = fixMinutes((int) Math.round(ishaHour * 60) + offsetMinutes);

        return new int[]{fajrMin, sunriseMin, dhuhrMin, asrMin, maghribMin, ishaMin};
    }

    /**
     * Determines next prayer, countdown, and active prayer state across midnight rollover and next-day Fajr.
     */
    public static NextPrayer getNextPrayer(Calendar now, double lat, double lon, String method, String madhhab, int offsetMinutes) {
        int[] times = calculate(now, lat, lon, method, madhhab, offsetMinutes);
        int[] prayerIndices = {0, 2, 3, 4, 5};
        int currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        int livePrayerIdx = -1;
        for (int idx : prayerIndices) {
            if (currentMinutes >= times[idx] && currentMinutes < times[idx] + 20) {
                livePrayerIdx = idx;
                break;
            }
        }

        int nextPrayerIndex = -1;
        int nextDiffMinutes = -1;
        boolean isTomorrow = false;
        for (int idx : prayerIndices) {
            if (times[idx] > currentMinutes) {
                nextPrayerIndex = idx;
                nextDiffMinutes = times[idx] - currentMinutes;
                break;
            }
        }

        int nextPrayerMinutes;
        if (nextPrayerIndex == -1) {
            nextPrayerIndex = 0;
            isTomorrow = true;
            Calendar tomorrow = (Calendar) now.clone();
            tomorrow.add(Calendar.DAY_OF_YEAR, 1);
            int[] tomorrowTimes = calculate(tomorrow, lat, lon, method, madhhab, offsetMinutes);
            nextPrayerMinutes = tomorrowTimes[0];
            nextDiffMinutes = (24 * 60 - currentMinutes) + nextPrayerMinutes;
        } else {
            nextPrayerMinutes = times[nextPrayerIndex];
        }

        return new NextPrayer(nextPrayerIndex, nextPrayerMinutes, nextDiffMinutes, isTomorrow, livePrayerIdx);
    }

    private static double sunAngleTime(double angle, double lat, double decl) {
        double val = (-sin(angle) - sin(lat) * sin(decl)) / (cos(lat) * cos(decl));
        if (val > 1.0 || val < -1.0) return Double.NaN;
        return acos(val) / 15.0;
    }

    private static double sin(double deg) { return Math.sin(Math.toRadians(deg)); }
    private static double cos(double deg) { return Math.cos(Math.toRadians(deg)); }
    private static double tan(double deg) { return Math.tan(Math.toRadians(deg)); }
    private static double asin(double x) { return Math.toDegrees(Math.asin(x)); }
    private static double acos(double x) { return Math.toDegrees(Math.acos(x)); }
    private static double atan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    private static double arccot(double x) { return Math.toDegrees(Math.atan(1.0 / x)); }

    private static double fixAngle(double a) {
        a = a - 360.0 * Math.floor(a / 360.0);
        return a < 0 ? a + 360.0 : a;
    }

    private static double fixHour(double h) {
        h = h - 24.0 * Math.floor(h / 24.0);
        return h < 0 ? h + 24.0 : h;
    }

    private static int fixMinutes(int m) {
        int r = m % 1440;
        return r < 0 ? r + 1440 : r;
    }
}
