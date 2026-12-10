package com.gathin.overhead;

/**
 * A reusable line of text for the per-frame drawing: appending numbers and strings into it allocates nothing, and
 * Canvas.drawText and Paint.measureText take its char array directly.
 */
final class CharBuf {
    char[] chars = new char[64];
    int len;

    CharBuf clear() {
        len = 0;
        return this;
    }

    private void room(int n) {
        if (len + n <= chars.length) return;
        char[] bigger = new char[Math.max(chars.length * 2, len + n)];
        System.arraycopy(chars, 0, bigger, 0, len);
        chars = bigger;
    }

    CharBuf append(char c) {
        room(1);
        chars[len++] = c;
        return this;
    }

    CharBuf append(CharSequence s) {
        if (s == null) return this;
        int n = s.length();
        room(n);
        for (int i = 0; i < n; i++) chars[len++] = s.charAt(i);
        return this;
    }

    /** Upper case, for the retro style (Latin letters and the usual accented ones). */
    CharBuf appendUpper(CharSequence s) {
        if (s == null) return this;
        int n = s.length();
        room(n);
        for (int i = 0; i < n; i++) chars[len++] = Character.toUpperCase(s.charAt(i));
        return this;
    }

    /** Words with a capital first letter and the rest small: the mockup's titleCase for aircraft descriptions. */
    CharBuf appendTitle(CharSequence s) {
        if (s == null) return this;
        int n = s.length();
        room(n);
        boolean start = true;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            chars[len++] = start ? Character.toUpperCase(c) : Character.toLowerCase(c);
            start = c == ' ' || c == '-';
        }
        return this;
    }

    /** A whole number, with {@code group} between thousands (0: none). */
    CharBuf append(long v, char group) {
        if (v < 0) {
            append('-');
            v = -v;
        }
        room(26);
        int start = len, digits = 0;
        do {
            if (group != 0 && digits > 0 && digits % 3 == 0) chars[len++] = group;
            chars[len++] = (char) ('0' + (v % 10));
            v /= 10;
            digits++;
        } while (v > 0);
        for (int i = start, j = len - 1; i < j; i++, j--) {
            char t = chars[i];
            chars[i] = chars[j];
            chars[j] = t;
        }
        return this;
    }

    /** A whole number with leading zeros to {@code width} digits. */
    CharBuf appendPadded(long v, int width) {
        int digits = 1;
        for (long t = Math.abs(v); t >= 10; t /= 10) digits++;
        if (v < 0) append('-');
        for (int i = digits; i < width; i++) append('0');
        return append(Math.abs(v), (char) 0);
    }

    boolean contentEquals(CharBuf o) {
        if (o.len != len) return false;
        for (int i = 0; i < len; i++) if (o.chars[i] != chars[i]) return false;
        return true;
    }

    @Override
    public String toString() {
        return new String(chars, 0, len);
    }
}
