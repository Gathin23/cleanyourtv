package io.github.abhaymhatre.marathipanchang;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** What the Warli screen says at one moment. No Android in here, so it can be tested. */
final class Scene {
    boolean night, gudi, modak, bankToday;
    /** How far along the path the Sun, or by night the Moon, has come: 0 to 1. */
    float path;
    float moonLit;
    boolean moonWaxing;
    String shake, tithi, date, nakshatra, yoga, part, time, dayNumber, left, right;
    /** The large line and the one under it, or null when the upcoming list shows instead. */
    String big, sub;
    /** Name, date or days left, and "1" for a bank holiday. */
    final List<String[]> upcoming = new ArrayList<>();

    static Scene at(ZonedDateTime now, City city, Holidays holidays, boolean hours24) {
        Scene s = new Scene();
        LocalDate today = now.toLocalDate();
        Region region = Marathi.REGION;
        Panchang p = Panchang.at(today, city);
        MonthSpan span = MonthSpan.of(p.sunrise, city, region);
        s.shake = "शालिवाहन शके " + region.digits(region.year(span));
        s.tithi = Marathi.day(span, p.tithi);
        s.date = Marathi.longDate(today);
        s.nakshatra = Marathi.NAKSHATRA[p.nakshatra - 1];
        s.yoga = Marathi.YOGA[p.yoga - 1];
        s.dayNumber = region.digits(today.getDayOfMonth());
        String clock = Marathi.clock(now, hours24);
        int space = clock.lastIndexOf(' ');
        s.part = space < 0 ? "" : clock.substring(0, space).replace("सायं.", "सायंकाळ");
        s.time = clock.substring(space + 1);

        long t = now.toInstant().toEpochMilli();
        long from = p.sunrise, to = p.sunset;
        if (p.hasSunrise && t < p.sunrise) {
            s.night = true;
            Panchang before = Panchang.at(today.minusDays(1), city);
            from = before.hasSunrise ? before.sunset : p.sunrise - 43_200_000L;
            to = p.sunrise;
        } else if (p.hasSunrise && t >= p.sunset) {
            s.night = true;
            Panchang after = Panchang.at(today.plusDays(1), city);
            from = p.sunset;
            to = after.hasSunrise ? after.sunrise : p.sunset + 43_200_000L;
        }
        if (p.hasSunrise) {
            s.path = Math.max(0, Math.min(1, (t - from) / (float) (to - from)));
            s.left = (s.night ? "सूर्यास्त " : "सूर्योदय ") + shortClock(from, city, hours24);
            s.right = (s.night ? "सूर्योदय " : "सूर्यास्त ") + shortClock(to, city, hours24);
        } else {
            s.path = .5f;
            s.left = s.right = "";
        }
        double elongation = Astro.elongation(Astro.julianDay(t));
        s.moonLit = (float) ((1 - Math.cos(Math.toRadians(elongation))) / 2);
        s.moonWaxing = elongation < 180;

        List<Holidays.Event> here = holidays.shownOn(today);
        List<Holidays.Event> ahead = holidays.countdowns(today);
        Holidays.Event soon = ahead.isEmpty() ? null : ahead.get(0);
        s.bankToday = holidays.bankHoliday(today);
        if (!here.isEmpty()) {
            Holidays.Event first = here.get(0);
            s.big = first.name;
            List<String> under = new ArrayList<>();
            for (Holidays.Event e : here) {
                if (e != first && under.size() < 2) under.add(e.name);
                if (e.moonrise != null && city.name.equals("Mumbai"))
                    under.add("चंद्रोदय " + Marathi.clock(today.atTime(e.moonrise).atZone(city.zone), hours24));
                s.modak |= e.moonrise != null;
                s.gudi |= e.name.equals("गुढीपाडवा");
            }
            s.modak &= first.moonrise != null || first.name.contains("गणेश");
            if (s.gudi) under.add(0, "नववर्षाच्या शुभेच्छा");
            if (soon != null && under.size() < 2) under.add(countdown(soon, today));
            s.sub = String.join("  ·  ", under);
        } else if (ahead.size() > 1) {
            for (Holidays.Event e : ahead.subList(0, Math.min(4, ahead.size())))
                s.upcoming.add(new String[]{e.name, inDays(e, today), holidays.bankHoliday(e.date) ? "1" : ""});
        } else if (soon != null) {
            s.big = countdown(soon, today);
            s.sub = weekdayDate(soon.date);
            s.bankToday = holidays.bankHoliday(soon.date);
        } else {
            for (Holidays.Event e : holidays.upcoming(today))
                s.upcoming.add(new String[]{e.name, weekdayDate(e.date), holidays.bankHoliday(e.date) ? "1" : ""});
        }
        return s;
    }

    static String countdown(Holidays.Event event, LocalDate today) {
        String when = inDays(event, today);
        return when.equals("उद्या") ? when + " " + event.name : event.name + " " + when;
    }

    private static String inDays(Holidays.Event event, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, event.date);
        return days == 1 ? "उद्या" : Marathi.REGION.digits((int) days) + " दिवसांनी";
    }

    /** "मंगळवार, २६ जानेवारी": the year goes without saying. */
    static String weekdayDate(LocalDate date) {
        String full = Marathi.longDate(date);
        return full.substring(0, full.lastIndexOf(' '));
    }

    private static String shortClock(long millis, City city, boolean hours24) {
        String clock = Marathi.clock(Instant.ofEpochMilli(millis).atZone(city.zone), hours24);
        return clock.substring(clock.lastIndexOf(' ') + 1);
    }
}
