package com.gathin.tvhome.prayer;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.CalculationParameters;
import com.batoulapps.adhan.Coordinates;
import com.batoulapps.adhan.HighLatitudeRule;
import com.batoulapps.adhan.Madhab;
import com.batoulapps.adhan.PrayerTimes;
import com.batoulapps.adhan.data.DateComponents;

import java.time.Instant;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;

/** One day's times, worked out on the TV by the adhan-java library. */
final class Times {
    static final String[] NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    /** Stored by code; "auto" follows the country. */
    static final String[] CODES = {"auto", "egypt", "makkah", "mwl", "karachi", "dubai", "kuwait", "qatar", "isna",
            "algeria", "tunisia", "morocco", "jordan", "turkey", "singapore"};
    static final String[] LABELS = {"تلقائي حسب البلد", "الهيئة المصرية العامة للمساحة", "أم القرى، مكة", "رابطة العالم الإسلامي",
            "جامعة العلوم الإسلامية، كراتشي", "دبي", "الكويت", "قطر", "أمريكا الشمالية (ISNA)", "الجزائر", "تونس", "المغرب",
            "الأردن", "تركيا", "سنغافورة وماليزيا وإندونيسيا"};

    /** Fajr, Dhuhr, Asr, Maghrib, Isha. */
    final Instant[] at = new Instant[5];
    final Instant sunrise;

    private Times(PrayerTimes t, int[] adjust, int ishaExtra) {
        java.util.Date[] d = {t.fajr, t.dhuhr, t.asr, t.maghrib, t.isha};
        // The library rounds to the minute but leaves the milliseconds of the moment it ran: two answers for one prayer
        // would differ, and the adhan could come twice.
        for (int i = 0; i < 5; i++) at[i] = d[i].toInstant().truncatedTo(ChronoUnit.MINUTES).plusSeconds(60L * (adjust[i] + (i == 4 ? ishaExtra : 0)));
        sunrise = t.sunrise.toInstant().truncatedTo(ChronoUnit.MINUTES);
    }

    static Times of(LocalDate day, double latitude, double longitude, String country, String method, boolean hanafi, int[] adjust) {
        String code = method.equals("auto") ? forCountry(country) : method;
        CalculationParameters p = parameters(code);
        p.madhab = hanafi ? Madhab.HANAFI : Madhab.SHAFI;
        // Far north, the summer sky never gets dark enough for the angles.
        p.highLatitudeRule = Math.abs(latitude) > 48 ? HighLatitudeRule.SEVENTH_OF_THE_NIGHT : HighLatitudeRule.MIDDLE_OF_THE_NIGHT;
        // Umm al-Qura: Isha is two hours after Maghrib in Ramadan instead of an hour and a half.
        int extra = code.equals("makkah") && HijrahDate.from(day).get(ChronoField.MONTH_OF_YEAR) == 9 ? 30 : 0;
        return new Times(new PrayerTimes(new Coordinates(latitude, longitude),
                new DateComponents(day.getYear(), day.getMonthValue(), day.getDayOfMonth()), p), adjust, extra);
    }

    static String forCountry(String country) {
        switch (country) {
            case "SA": case "YE": return "makkah";
            case "AE": return "dubai";
            case "KW": return "kuwait";
            case "QA": return "qatar";
            case "PK": return "karachi";
            case "US": case "CA": return "isna";
            case "DZ": return "algeria";
            case "TN": return "tunisia";
            case "MA": return "morocco";
            case "JO": return "jordan";
            case "TR": return "turkey";
            case "MY": case "ID": return "singapore";
            case "EG": case "SD": case "SY": case "LB": case "LY": case "PS": case "IQ": return "egypt";
            default: return "mwl";
        }
    }

    static String label(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return LABELS[i];
        return LABELS[0];
    }

    private static CalculationParameters parameters(String code) {
        switch (code) {
            case "makkah": return CalculationMethod.UMM_AL_QURA.getParameters();
            case "mwl": return CalculationMethod.MUSLIM_WORLD_LEAGUE.getParameters();
            case "karachi": return CalculationMethod.KARACHI.getParameters();
            case "dubai": return CalculationMethod.DUBAI.getParameters();
            case "kuwait": return CalculationMethod.KUWAIT.getParameters();
            case "qatar": return CalculationMethod.QATAR.getParameters();
            case "isna": return CalculationMethod.NORTH_AMERICA.getParameters();
            case "singapore": return CalculationMethod.SINGAPORE.getParameters();
            case "algeria": return new CalculationParameters(18, 17);
            case "tunisia": return new CalculationParameters(18, 18);
            case "morocco": return new CalculationParameters(19, 17);
            case "jordan": return new CalculationParameters(18, 18);
            case "turkey": return new CalculationParameters(18, 17);
            default:
                CalculationParameters p = CalculationMethod.EGYPTIAN.getParameters();
                // The library adds a minute to Dhuhr; the survey authority's table does not (EgyptTest).
                p.methodAdjustments.dhuhr = 0;
                return p;
        }
    }
}
