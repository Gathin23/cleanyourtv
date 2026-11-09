package com.gathin.tvhome;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Pure Java offline astronomical prayer times calculator (MWL / Shafi).
 * Newcastle upon Tyne default coordinates: Lat 54.9783, Lon -1.6178.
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

    private PrayerTimesCalc() {}

    /**
     * Calculates prayer times for a given day and coordinates.
     * Returns an array of 6 minutes from midnight [Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha].
     */
    public static int[] calculate(Calendar cal, double lat, double lon) {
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

        // Sun angles: UK / Newcastle unified timetable (Fajr = 14.3 deg, Isha = 13.3 deg, Sunrise/Sunset = 0.833 deg)
        double sunriseHour = noon - sunAngleTime(0.833, lat, decl);
        double sunsetHour = noon + sunAngleTime(0.833, lat, decl);
        double fajrHour = noon - sunAngleTime(14.3, lat, decl);
        double ishaHour = noon + sunAngleTime(13.3, lat, decl);

        // Asr (Shafi / Standard: shadow factor = 1)
        double asrAngle = -arccot(1.0 + tan(Math.abs(lat - decl)));
        double asrHour = noon + sunAngleTime(asrAngle, lat, decl);

        int fajrMin = (int) Math.round(fajrHour * 60);
        int sunriseMin = (int) Math.round(sunriseHour * 60);
        int dhuhrMin = (int) Math.round(noon * 60);
        int asrMin = (int) Math.round(asrHour * 60);
        int maghribMin = (int) Math.round(sunsetHour * 60);
        int ishaMin = (int) Math.round(ishaHour * 60);

        return new int[]{fajrMin, sunriseMin, dhuhrMin, asrMin, maghribMin, ishaMin};
    }

    private static double sunAngleTime(double angle, double lat, double decl) {
        double val = (-sin(angle) - sin(lat) * sin(decl)) / (cos(lat) * cos(decl));
        if (val > 1.0) val = 1.0;
        if (val < -1.0) val = -1.0;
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
}
