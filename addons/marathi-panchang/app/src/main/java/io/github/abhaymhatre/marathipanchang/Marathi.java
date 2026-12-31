package io.github.abhaymhatre.marathipanchang;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.TimeZone;

/** Everything this build writes in Marathi, whatever language the TV itself is set to. */
final class Marathi {
    static final Region REGION = Region.MARATHI;
    static final Locale LOCALE = Locale.forLanguageTag("mr-IN");

    static final String[] TITHI = {"प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी", "षष्ठी",
            "सप्तमी", "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी"};
    static final String[] NAKSHATRA = {"अश्विनी", "भरणी", "कृत्तिका", "रोहिणी", "मृगशीर्ष",
            "आर्द्रा", "पुनर्वसू", "पुष्य", "आश्लेषा", "मघा", "पूर्वा फाल्गुनी",
            "उत्तरा फाल्गुनी", "हस्त", "चित्रा", "स्वाती", "विशाखा", "अनुराधा", "ज्येष्ठा",
            "मूळ", "पूर्वाषाढा", "उत्तराषाढा", "श्रवण", "धनिष्ठा", "शततारका",
            "पूर्वाभाद्रपदा", "उत्तराभाद्रपदा", "रेवती"};
    static final String[] YOGA = {"विष्कंभ", "प्रीती", "आयुष्मान", "सौभाग्य", "शोभन", "अतिगंड",
            "सुकर्मा", "धृती", "शूल", "गंड", "वृद्धी", "ध्रुव", "व्याघात", "हर्षण", "वज्र",
            "सिद्धी", "व्यतीपात", "वरीयान", "परिघ", "शिव", "सिद्ध", "साध्य", "शुभ", "शुक्ल",
            "ब्रह्म", "ऐंद्र", "वैधृती"};
    /** In the order of Panchang.KARANA: seven movable, then the four fixed ones. */
    static final String[] KARANA = {"बव", "बालव", "कौलव", "तैतिल", "गर", "वणिज", "विष्टी",
            "किंस्तुघ्न", "शकुनी", "चतुष्पाद", "नाग"};
    private static final String[] WEEKDAY = {"सोमवार", "मंगळवार", "बुधवार", "गुरुवार", "शुक्रवार",
            "शनिवार", "रविवार"};
    /** Sunday first, as the month grid runs. */
    static final String[] WEEKDAY_SHORT = {"रवि", "सोम", "मंगळ", "बुध", "गुरु", "शुक्र", "शनि"};
    private static final String[] CIVIL_MONTH = {"जानेवारी", "फेब्रुवारी", "मार्च", "एप्रिल", "मे",
            "जून", "जुलै", "ऑगस्ट", "सप्टेंबर", "ऑक्टोबर", "नोव्हेंबर", "डिसेंबर"};
    /** In the order of City.ALL. */
    static final String[] CITY = {"उज्जैन", "दिल्ली", "मुंबई", "बंगळुरू", "चेन्नई", "कोलकाता",
            "हैदराबाद", "अहमदाबाद", "पुणे", "जयपूर", "लखनौ", "कानपूर", "नागपूर", "इंदूर", "भोपाळ",
            "पाटणा", "वाराणसी", "कोची", "तिरुवनंतपुरम", "गुवाहाटी", "भुवनेश्वर", "हरिद्वार",
            "अमृतसर", "चंडीगड", "सुरत", "नाशिक", "मदुराई", "तिरुपती", "लंडन", "न्यूयॉर्क", "टोरंटो",
            "शिकागो", "ह्युस्टन", "सॅन फ्रान्सिस्को", "दुबई", "सिंगापूर", "सिडनी", "मेलबर्न",
            "ऑकलंड", "नैरोबी", "पोर्ट लुईस", "पोर्ट ऑफ स्पेन", "पारामारिबो", "सुवा"};

    private Marathi() { }

    static String tithiLabel(int tithi) {
        if (tithi == 15) return "पौर्णिमा";
        if (tithi == 30) return "अमावस्या";
        return REGION.paksha[Panchang.krishna(tithi) ? 1 : 0] + " " + TITHI[Panchang.lunarDay(tithi) - 1];
    }

    static String specialDay(int tithi) {
        if (tithi == 15 || tithi == 30) return tithiLabel(tithi);
        return tithi == 11 || tithi == 26 ? "एकादशी" : null;
    }

    static String karanaName(int index) {
        if (index == 0) return KARANA[7];
        return index <= 56 ? KARANA[(index - 1) % 7] : KARANA[8 + (index - 57)];
    }

    static String month(MonthSpan span) { return (span.adhika ? REGION.adhika : "") + REGION.month(span); }

    /** "मार्गशीर्ष कृष्ण सप्तमी", the way a Marathi panchang names the day. */
    static String day(MonthSpan span, int tithi) { return month(span) + " " + tithiLabel(tithi); }

    static String city(City city) { return CITY[City.indexOf(city.name)]; }

    /** India's one time zone covers every Indian city listed; a Marathi panchang starts on Mumbai. */
    static City defaultCity() {
        String id = TimeZone.getDefault().getID();
        return id.equals("Asia/Kolkata") || id.equals("Asia/Calcutta")
                ? City.cityNamed("Mumbai") : City.forTimeZone();
    }

    static String shortDate(LocalDate date) {
        return REGION.digits(date.getDayOfMonth()) + " " + CIVIL_MONTH[date.getMonthValue() - 1]
                + " " + REGION.digits(date.getYear());
    }

    static String longDate(LocalDate date) {
        return WEEKDAY[date.getDayOfWeek().getValue() - 1] + ", " + shortDate(date);
    }

    private static String partOfDay(int hour) {
        if (hour < 4 || hour >= 20) return "रात्री";
        if (hour < 6) return "पहाटे";
        if (hour < 12) return "सकाळी";
        return hour < 16 ? "दुपारी" : "सायं.";
    }

    static String clock(ZonedDateTime time, boolean hours24) {
        String digits = REGION.digits(DateTimeFormatter.ofPattern(hours24 ? "HH:mm" : "h:mm", Locale.ROOT)
                .format(time));
        return hours24 ? digits : partOfDay(time.getHour()) + " " + digits;
    }

    /** "सकाळी १०:२८ – ११:५०": the part of the day is said twice only when it changes. */
    static String[] range(long start, long end, City city, boolean hours24) {
        ZonedDateTime from = Instant.ofEpochMilli(start).atZone(city.zone);
        ZonedDateTime to = Instant.ofEpochMilli(end).atZone(city.zone);
        String last = clock(to, hours24);
        if (!hours24 && partOfDay(from.getHour()).equals(partOfDay(to.getHour()))) {
            last = last.substring(last.lastIndexOf(' ') + 1);
        }
        return new String[]{clock(from, hours24), last};
    }
}
