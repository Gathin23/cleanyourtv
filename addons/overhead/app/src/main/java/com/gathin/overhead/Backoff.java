package com.gathin.overhead;

/**
 * How long to wait before the next poll. A refused request (4xx, including 403 and 429) waits a minute and
 * doubles up to 15: adsb.fi may ban an address that keeps sending bad requests, so we stay well clear. A server
 * or network failure (5xx, or code 0 for an I/O error) retries sooner, from 8 s up to 2 min. A good answer
 * resets both. Not thread-safe: one poll thread owns it.
 */
final class Backoff {
    static final long OK_MS = 4_000;
    static final long CLIENT_MS = 60_000, CLIENT_MAX_MS = 15 * 60_000;
    static final long SERVER_MS = 8_000, SERVER_MAX_MS = 2 * 60_000;

    private int clientFails, serverFails;

    long next(boolean ok, int httpCode) {
        if (ok) {
            clientFails = serverFails = 0;
            return OK_MS;
        }
        if (httpCode == 0 || (httpCode >= 500 && httpCode <= 599)) {
            return grow(SERVER_MS, ++serverFails, SERVER_MAX_MS);
        }
        // 4xx, and anything else odd (a 3xx we could not follow, a 204): treat as refused, the cautious side.
        return grow(CLIENT_MS, ++clientFails, CLIENT_MAX_MS);
    }

    private static long grow(long base, int fails, long max) {
        int doublings = Math.min(fails - 1, 20);
        return Math.min(max, base << doublings);
    }
}
