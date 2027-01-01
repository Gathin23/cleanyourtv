package home.phoneremote;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** How the app and its key helper recognise each other on the TV: both prove they know one random secret. */
final class Proof {
    private Proof() {}

    static String nonce() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return Pairing.hex(b);
    }

    static String of(String secret, String role, String nonceA, String nonceB) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Pairing.hex(m.doFinal((role + "|" + nonceA + "|" + nonceB).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new AssertionError(e);
        }
    }

    static boolean same(String a, String b) {
        return a != null && b != null && java.security.MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
