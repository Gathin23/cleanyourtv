package home.phoneremote;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Who may control the TV. A phone trades the six digits on the TV screen for a random 256-bit token. A code
 * exists only while the pairing screen is open, for three minutes, and five wrong guesses end pairing until
 * the screen is opened again.
 */
final class Pairing {
    static final int MAX_PHONES = 6;
    static final int MAX_TRIES = 5;
    static final long CODE_MS = 3 * 60_000L;

    interface Store { String load(); void save(String s); }

    private final Store store;
    private final SecureRandom random = new SecureRandom();
    private final List<String> hashes = new ArrayList<>();
    private String code;
    private long codeEnds;
    private int tries;
    private boolean locked;

    Pairing(Store store) {
        this.store = store;
        for (String h : store.load().split(",")) if (h.length() == 64) hashes.add(h);
    }

    /** The code to show now; a new one when the last has run out. Null once locked. */
    synchronized String open(long now) {
        if (locked) return null;
        if (code == null || now >= codeEnds) {
            code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
            codeEnds = now + CODE_MS;
        }
        return code;
    }

    synchronized void close() {
        code = null;
        tries = 0;
        locked = false;
    }

    synchronized boolean isLocked() { return locked; }

    /** A new token for the right code, else null. A code works once. */
    synchronized String pair(String guess, long now) {
        if (code == null || locked || now >= codeEnds) return null;
        if (guess == null || !same(code, guess)) {
            if (++tries >= MAX_TRIES) {
                locked = true;
                code = null;
            }
            return null;
        }
        code = null;
        tries = 0;
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = hex(raw);
        while (hashes.size() >= MAX_PHONES) hashes.remove(0);
        hashes.add(hash(token));
        save();
        return token;
    }

    synchronized boolean allowed(String token) {
        if (token == null || token.length() != 64) return false;
        String h = hash(token);
        boolean ok = false;
        for (String known : hashes) ok |= same(known, h);
        return ok;
    }

    synchronized void forget(String token) {
        if (token != null && hashes.remove(hash(token))) save();
    }

    synchronized void forgetAll() {
        hashes.clear();
        save();
    }

    synchronized int count() { return hashes.size(); }

    private void save() { store.save(String.join(",", hashes)); }

    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    static String hash(String s) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder(b.length * 2);
        for (byte x : b) s.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        return s.toString();
    }

    @Override public String toString() { return "Pairing" + Arrays.asList(hashes.size(), locked); }
}
