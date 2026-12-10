package com.gathin.overhead;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CharBufTest {

    @Test
    public void numbersWithAndWithoutGrouping() {
        CharBuf b = new CharBuf();
        assertEquals("0", b.clear().append(0, ',').toString());
        assertEquals("999", b.clear().append(999, ',').toString());
        assertEquals("1,000", b.clear().append(1000, ',').toString());
        assertEquals("37,950", b.clear().append(37950, ',').toString());
        assertEquals("-1 234 567", b.clear().append(-1234567, ' ').toString());
        assertEquals("12345", b.clear().append(12345, (char) 0).toString());
        assertEquals("FL050", b.clear().append("FL").appendPadded(50, 3).toString());
        assertEquals("09:05", b.clear().appendPadded(9, 2).append(':').appendPadded(5, 2).toString());
        assertEquals("350", b.clear().appendPadded(350, 3).toString());
    }

    @Test
    public void caseAndGrowth() {
        CharBuf b = new CharBuf();
        assertEquals("WZZ1234", b.clear().appendUpper("wzz1234").toString());
        assertEquals("Airbus A320-251n", b.clear().appendTitle("AIRBUS A320-251N").toString());
        assertEquals("Boeing 737-800", b.clear().appendTitle("BOEING 737-800").toString());
        StringBuilder long1 = new StringBuilder();
        for (int i = 0; i < 300; i++) long1.append('x');
        assertEquals(300, b.clear().append(long1).len);
        assertEquals(long1.toString(), b.toString());
        b.clear().append((CharSequence) null);
        assertEquals(0, b.len);
    }
}
