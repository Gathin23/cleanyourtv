package com.gathin.villagesanctuary;

/** Visual weather categories distilled from Open-Meteo WMO codes. */
enum WeatherKind {
    CLEAR(0, "Clear"),
    PARTLY_CLOUDY(2, "Partly Cloudy"),
    CLOUDY(3, "Cloudy"),
    FOG(45, "Fog"),
    DRIZZLE(53, "Drizzle"),
    RAIN(63, "Rain"),
    THUNDERSTORM(95, "Storm");

    final int representativeCode;
    final String label;

    WeatherKind(int representativeCode, String label) {
        this.representativeCode = representativeCode;
        this.label = label;
    }

    static WeatherKind fromWmoCode(int code) {
        if (code <= 1) return CLEAR;
        if (code == 2) return PARTLY_CLOUDY;
        if (code == 3) return CLOUDY;
        if (code == 45 || code == 48) return FOG;
        if ((code >= 51 && code <= 57)) return DRIZZLE;
        if ((code >= 61 && code <= 67) || (code >= 71 && code <= 86)) return RAIN;
        if (code >= 95) return THUNDERSTORM;
        return PARTLY_CLOUDY;
    }

    float rainStrength() {
        switch (this) {
            case DRIZZLE: return 0.42f;
            case RAIN: return 0.85f;
            case THUNDERSTORM: return 1.0f;
            default: return 0f;
        }
    }

    float cloudCover() {
        switch (this) {
            case CLEAR: return 0.35f;
            case PARTLY_CLOUDY: return 0.65f;
            case FOG: return 0.55f;
            case CLOUDY: return 0.90f;
            case DRIZZLE: return 0.92f;
            case RAIN:
            case THUNDERSTORM: return 1.0f;
            default: return 0.5f;
        }
    }
}
