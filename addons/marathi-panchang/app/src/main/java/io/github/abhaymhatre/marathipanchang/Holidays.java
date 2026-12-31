package io.github.abhaymhatre.marathipanchang;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** The festival file: Marathi names, dates and how early each is announced. */
final class Holidays {
    static final int WEEK = 2, DAY = 1, OFF = 0;

    static final class Event {
        final LocalDate date;
        final String name;
        final int notice;
        final boolean vrat;
        final LocalTime moonrise;
        Event(LocalDate date, String name, int notice, boolean vrat, LocalTime moonrise) {
            this.date = date; this.name = name; this.notice = notice; this.vrat = vrat; this.moonrise = moonrise;
        }
    }

    private final TreeMap<LocalDate, List<Event>> events = new TreeMap<>();
    private final Set<LocalDate> bank = new HashSet<>();

    /** Throws IllegalArgumentException for anything but a complete, well-formed file. */
    static Holidays parse(String text) {
        Holidays out = new Holidays();
        Map<String, Integer> notice = new HashMap<>();
        TreeMap<LocalDate, LocalTime> sankashti = new TreeMap<>();
        TreeSet<LocalDate> ekadashi = new TreeSet<>();
        boolean version = false;
        int festivals = 0;
        try {
            for (String line : text.split("\n")) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] f = line.split("\\s*\\|\\s*");
                switch (f[0]) {
                    case "version": version = f[1].equals("1"); break;
                    case "notice": notice.put(f[1], notice(f[2])); break;
                    case "bank": for (String d : f[1].split(" +")) out.bank.add(LocalDate.parse(d)); break;
                    case "ekadashi": for (String d : f[1].split(" +")) ekadashi.add(LocalDate.parse(d)); break;
                    case "sankashti":
                        for (String d : f[1].split(" +")) {
                            String[] at = d.split("@");
                            sankashti.put(LocalDate.parse(at[0]), LocalTime.parse(at[1]));
                        }
                        break;
                    case "festival":
                        festivals++;
                        int level = notice(f[3]);
                        for (String d : f[4].split(" +")) out.add(new Event(LocalDate.parse(d), f[2], level, false, null));
                        break;
                    default: break; // A newer file may say more than this version reads.
                }
            }
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Bad festival file", e);
        }
        if (!version || festivals < 10 || sankashti.isEmpty()) throw new IllegalArgumentException("Incomplete festival file");
        for (Map.Entry<LocalDate, LocalTime> s : sankashti.entrySet()) {
            boolean angarki = s.getKey().getDayOfWeek() == DayOfWeek.TUESDAY;
            out.add(new Event(s.getKey(), angarki ? "अंगारकी चतुर्थी" : "संकष्टी चतुर्थी",
                    notice.getOrDefault(angarki ? "angarki" : "sankashti", DAY), true, s.getValue()));
        }
        for (LocalDate d : ekadashi) {
            boolean named = false;
            for (Event e : out.on(d)) named |= e.name.endsWith("एकादशी");
            if (!named) out.add(new Event(d, "एकादशी", notice.getOrDefault("ekadashi", DAY), true, null));
        }
        return out;
    }

    private static int notice(String word) {
        switch (word) {
            case "week": return WEEK;
            case "day": return DAY;
            case "off": return OFF;
            default: throw new IllegalArgumentException(word);
        }
    }

    private void add(Event event) {
        events.computeIfAbsent(event.date, d -> new ArrayList<>()).add(event);
    }

    /** Everything on that day, hidden entries too. */
    private List<Event> on(LocalDate date) { return events.getOrDefault(date, new ArrayList<>()); }

    /** That day's shown events, the most important first. */
    List<Event> shownOn(LocalDate date) {
        List<Event> out = new ArrayList<>();
        for (int level = WEEK; level > OFF; level--)
            for (int vrat = 0; vrat < 2; vrat++)
                for (Event e : on(date)) if (e.notice == level && e.vrat == (vrat == 1)) out.add(e);
        return out;
    }

    boolean bankHoliday(LocalDate date) { return bank.contains(date); }

    /** The events announced early that are 1 to 7 days away, the nearest first. */
    List<Event> countdowns(LocalDate today) {
        List<Event> out = new ArrayList<>();
        for (int i = 1; i <= 7; i++)
            for (Event e : shownOn(today.plusDays(i))) if (e.notice == WEEK) out.add(e);
        return out;
    }

    /** The next vrat, festival and bank holiday after today, in date order and never the same twice. */
    List<Event> upcoming(LocalDate today) {
        Event vrat = null, festival = null, holiday = null;
        for (LocalDate d : events.tailMap(today, false).keySet()) {
            for (Event e : shownOn(d)) {
                if (e.vrat) { if (vrat == null) vrat = e; }
                else if (bank.contains(d) && holiday == null) holiday = e;
                else if (festival == null) festival = e;
            }
            if (vrat != null && festival != null && holiday != null) break;
        }
        List<Event> out = new ArrayList<>();
        for (Event e : new Event[]{vrat, festival, holiday}) if (e != null) out.add(e);
        out.sort((a, b) -> a.date.compareTo(b.date));
        return out;
    }
}
