package com.jainpanchang.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Published festival dates, calculated for Delhi. */
public class JainPanchangTest {
    private TimeZone before;

    @Before public void indianTime() {
        before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @After public void restore() { TimeZone.setDefault(before); }

    private static JainPanchang.Info on(int y, int m, int d, boolean amanta) {
        return JainPanchang.info(new GregorianCalendar(y, m - 1, d, 12, 0), 28.61, 77.21, amanta);
    }

    private static void festival(int y, int m, int d, String name) {
        String f = on(y, m, d, false).festival;
        assertNotNull(name + " " + y, f);
        assertTrue(f, f.contains(name));
    }

    @Test public void festivalsFallOnTheirPublishedDates() {
        festival(2025, 4, 10, "महावीर जन्म कल्याणक");
        festival(2025, 4, 30, "अक्षय तृतीया");
        festival(2025, 8, 28, "उत्तम क्षमा");
        festival(2025, 9, 6, "अनंत चतुर्दशी");
        festival(2026, 3, 31, "महावीर जन्म कल्याणक");
    }

    @Test public void diwaliGoesByTheEvening() {
        festival(2025, 10, 20, "महावीर निर्वाण");
        festival(2025, 10, 21, "वीर निर्वाण संवत्");
        festival(2026, 11, 8, "महावीर निर्वाण");
    }

    @Test public void everyYearHasTheKalyanaksOfAllTirthankaras() {
        StringBuilder all = new StringBuilder();
        Calendar c = new GregorianCalendar(2025, Calendar.MARCH, 30, 12, 0);
        for (int i = 0; i < 355; i++, c.add(Calendar.DATE, 1)) {
            JainPanchang.Info info = JainPanchang.info(c, 28.61, 77.21, false);
            if (info.kalyanak != null) all.append(info.kalyanak).append('\n');
        }
        for (String n : new String[] {"आदिनाथ", "अजितनाथ", "शांतिनाथ", "नेमिनाथ", "पार्श्वनाथ", "महावीर"}) {
            assertTrue(n, all.indexOf(n) >= 0);
        }
    }

    @Test public void amantaChangesOnlyTheKrishnaMonthName() {
        Calendar c = new GregorianCalendar(2025, Calendar.JANUARY, 1, 12, 0);
        for (int i = 0; i < 365; i++, c.add(Calendar.DATE, 1)) {
            JainPanchang.Info p = JainPanchang.info(c, 28.61, 77.21, false);
            JainPanchang.Info a = JainPanchang.info(c, 28.61, 77.21, true);
            assertEquals(p.t, a.t);
            assertEquals(p.festival, a.festival);
            assertEquals(p.kalyanak, a.kalyanak);
            assertEquals(p.shukla ? p.month : (p.month + 11) % 12, a.month);
        }
    }
}
