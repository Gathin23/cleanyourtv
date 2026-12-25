package io.github.magicdude4eva.orrery;

/**
 * Where the planets and the Moon are, good to a fraction of a degree between 1800 and 2050: the approximate
 * elements published by JPL's Solar System Dynamics group, and the largest terms of the Moon's motion.
 */
final class Kepler {

    static final int MERCURY = 0, VENUS = 1, EARTH = 2, MARS = 3, JUPITER = 4, SATURN = 5, URANUS = 6, NEPTUNE = 7;

    // semi-major axis (au), eccentricity, inclination, mean longitude and its change per century, perihelion and its
    // change per century, ascending node (degrees, J2000)
    private static final double[][] E = {
            {.38709927, .20563593, 7.00497902, 252.25032350, 149472.67411175, 77.45779628, .16047689, 48.33076593},
            {.72333566, .00677672, 3.39467605, 181.97909950, 58517.81538729, 131.60246718, .00268329, 76.67984255},
            {1.00000261, .01671123, 0, 100.46457166, 35999.37244981, 102.93768193, .32327364, 0},
            {1.52371034, .09339410, 1.84969142, -4.55343205, 19140.30268499, -23.94362959, .44441088, 49.55953891},
            {5.20288700, .04838624, 1.30439695, 34.39644051, 3034.74612775, 14.72847983, .21252668, 100.47390909},
            {9.53667594, .05386179, 2.48599187, 49.95424423, 1222.49362201, 92.59887831, -.41897216, 113.66242448},
            {19.18916464, .04725744, .77263783, 313.23810451, 428.48202785, 170.95427630, .40805281, 74.01692503},
            {30.06992276, .00859048, 1.77004347, -55.12002969, 218.45945325, 44.96476227, -.32241464, 131.78422574}};

    private Kepler() { }

    /** Days since noon of 1 January 2000. */
    static double days(double epochMs) {
        return epochMs / 86400000.0 - 10957.5;
    }

    /** Heliocentric ecliptic x, y, z in au. */
    static double[] helio(int planet, double days) {
        double[] e = E[planet];
        double t = days / 36525, peri = e[5] + e[6] * t, m = Math.toRadians((e[3] + e[4] * t - peri) % 360), ec = e[1], u = m;
        for (int i = 0; i < 8; i++) u -= (u - ec * Math.sin(u) - m) / (1 - ec * Math.cos(u));
        double x = e[0] * (Math.cos(u) - ec), y = e[0] * Math.sqrt(1 - ec * ec) * Math.sin(u);
        double w = Math.toRadians(peri - e[7]), n = Math.toRadians(e[7]), inc = Math.toRadians(e[2]);
        double cw = Math.cos(w), sw = Math.sin(w), cn = Math.cos(n), sn = Math.sin(n), ci = Math.cos(inc), si = Math.sin(inc);
        return new double[] {(cw * cn - sw * sn * ci) * x + (-sw * cn - cw * sn * ci) * y,
                (cw * sn + sw * cn * ci) * x + (-sw * sn + cw * cn * ci) * y, sw * si * x + cw * si * y};
    }

    /** Heliocentric longitude in radians. */
    static double longitude(int planet, double days) {
        double[] v = helio(planet, days);
        return Math.atan2(v[1], v[0]);
    }

    /** Geocentric ecliptic longitude and latitude in radians. */
    static double[] geo(int planet, double days) {
        double[] a = helio(planet, days), b = helio(EARTH, days);
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return new double[] {Math.atan2(y, x), Math.atan2(z, Math.hypot(x, y))};
    }

    static double[] sun(double days) {
        double[] b = helio(EARTH, days);
        return new double[] {Math.atan2(-b[1], -b[0]), 0};
    }

    static double[] moon(double d) {
        double l = Math.toRadians(218.316 + 13.176396 * d), m = Math.toRadians(134.963 + 13.064993 * d), f = Math.toRadians(93.272 + 13.229350 * d);
        double e = Math.toRadians(297.850 + 12.190749 * d), s = Math.toRadians(357.529 + .98560028 * d);
        double lon = l + Math.toRadians(6.289 * Math.sin(m) + 1.274 * Math.sin(2 * e - m) + .658 * Math.sin(2 * e) + .214 * Math.sin(2 * m)
                - .186 * Math.sin(s) - .114 * Math.sin(2 * f));
        double lat = Math.toRadians(5.128 * Math.sin(f) + .281 * Math.sin(m + f) + .278 * Math.sin(m - f) + .173 * Math.sin(2 * e - f));
        return new double[] {lon, lat};
    }

    /** The Moon's angle ahead of the Sun, 0 (new) to 2 pi. */
    static double phase(double d) {
        double a = (moon(d)[0] - sun(d)[0]) % (2 * Math.PI);
        return a < 0 ? a + 2 * Math.PI : a;
    }

    /** Ecliptic to right ascension and declination, radians. */
    static double[] equatorial(double[] ecl) {
        double o = Math.toRadians(23.4393), cl = Math.cos(ecl[1]), x = cl * Math.cos(ecl[0]), y = cl * Math.sin(ecl[0]), z = Math.sin(ecl[1]);
        double yy = y * Math.cos(o) - z * Math.sin(o), zz = y * Math.sin(o) + z * Math.cos(o);
        return new double[] {Math.atan2(yy, x), Math.asin(zz)};
    }

    /** Local sidereal time in radians for an east longitude in degrees. */
    static double sidereal(double days, double east) {
        return Math.toRadians((280.46062 + 360.98564736629 * days + east) % 360);
    }

    /** Azimuth from north through east, and altitude, in radians. */
    static double[] horizon(double ra, double dec, double sidereal, double lat) {
        double h = sidereal - ra, sa = Math.sin(dec) * Math.sin(lat) + Math.cos(dec) * Math.cos(lat) * Math.cos(h);
        return new double[] {Math.atan2(-Math.cos(dec) * Math.sin(h), Math.sin(dec) * Math.cos(lat) - Math.cos(dec) * Math.cos(h) * Math.sin(lat)), Math.asin(sa)};
    }
}
