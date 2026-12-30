package io.github.betelheize.soundcheck;

import java.util.Arrays;

/**
 * Which frame of the stream leaves the TV when. Fed with what AudioTrack.getTimestamp() says, it keeps the moment
 * frame 0 was, or would have been, presented: the middle one of the last few readings. A reading that is stale,
 * repeated or impossible changes nothing, and when the output changes everything before it is forgotten.
 */
final class AudioClock {

    static final long MS = 1_000_000L;
    static final long STALE = 3000 * MS;
    /** Readings further than this from the rest belong to another output, if they keep coming. */
    private static final long JUMP = 20 * MS;
    private static final long STEADY = 6 * MS;
    private static final int KEEP = 5, ENOUGH = 3, STRANGERS = 3;

    private final int rate;
    private final long[] zeros = new long[KEEP];
    private final long[] sorted = new long[KEEP];
    private int count, next, strangers;
    private long since = Long.MIN_VALUE, lastNanos = Long.MIN_VALUE, zero;

    AudioClock(int rate) {
        this.rate = rate;
    }

    /** The full position behind the low 32 bits a track reports: the newest one not past what was written. */
    static long unwrap(long raw, long written) {
        return written - ((written - raw) & 0xffffffffL);
    }

    /** Takes one reading; false if it was of no use. */
    synchronized boolean add(long raw, long nanos, long written, long now) {
        if (nanos <= since || nanos <= lastNanos || now - nanos > STALE) return false;
        long frames = unwrap(raw, written);
        if (frames <= 0) return false;
        lastNanos = nanos;
        long at = nanos - nanosOf(frames);
        if (count > 0 && Math.abs(at - zero) > JUMP) {
            if (++strangers < STRANGERS) return false;
            count = next = 0;
        }
        strangers = 0;
        zeros[next] = at;
        next = (next + 1) % KEEP;
        if (count < KEEP) count++;
        System.arraycopy(zeros, 0, sorted, 0, count);
        Arrays.sort(sorted, 0, count);
        zero = sorted[count / 2];
        return true;
    }

    /** The output changed at this moment: only later readings count. */
    synchronized void restart(long now) {
        since = now;
        count = next = strangers = 0;
    }

    synchronized boolean any(long now) {
        return count > 0 && now - lastNanos <= STALE;
    }

    /** Enough recent readings that agree. */
    synchronized boolean steady(long now) {
        return any(now) && count >= ENOUGH && sorted[count - 1] - sorted[0] <= STEADY;
    }

    synchronized long frameAt(long nanos) {
        return Math.round((nanos - zero) * (double) rate / 1e9);
    }

    synchronized long timeOf(long frame) {
        return zero + nanosOf(frame);
    }

    long nanosOf(long frames) {
        return Math.round(frames * 1e9 / rate);
    }
}
