package home.phoneremote;

import android.content.Context;
import android.util.Base64;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/** The TV's private key is made here and never leaves the app. Only its public half is exported to be signed. */
final class Tls {
    private Tls() {}

    private static File file(Context c, String name) { return new File(c.getFilesDir(), name); }

    static synchronized String publicKey(Context c) throws GeneralSecurityException, IOException {
        File pub = file(c, "tls.pub"), key = file(c, "tls.key");
        if (!pub.exists() || !key.exists()) {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair p = g.generateKeyPair();
            Files.write(key.toPath(), p.getPrivate().getEncoded());
            Files.write(pub.toPath(), p.getPublic().getEncoded());
        }
        return Base64.encodeToString(Files.readAllBytes(pub.toPath()), Base64.NO_WRAP);
    }

    /** Stores a certificate for our own key; any other is refused. */
    static synchronized void setCertificate(Context c, String base64Der) throws GeneralSecurityException, IOException {
        byte[] der = Base64.decode(base64Der, Base64.DEFAULT);
        X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(der));
        byte[] ours = Files.readAllBytes(file(c, "tls.pub").toPath());
        if (!Arrays.equals(cert.getPublicKey().getEncoded(), ours)) throw new GeneralSecurityException("not our key");
        cert.checkValidity();
        Files.write(file(c, "tls.crt").toPath(), der);
    }

    static boolean ready(Context c) { return file(c, "tls.crt").exists(); }

    private static X509Certificate certificate(Context c) throws GeneralSecurityException, IOException {
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(
                new ByteArrayInputStream(Files.readAllBytes(file(c, "tls.crt").toPath())));
    }

    /** The name in the certificate: the address the phone opens, and the only names requests may ask for. */
    static String host(Context c) {
        try {
            Collection<List<?>> names = certificate(c).getSubjectAlternativeNames();
            for (List<?> n : names) if (Integer.valueOf(2).equals(n.get(0))) return (String) n.get(1);
        } catch (GeneralSecurityException | IOException | NullPointerException ignored) {
        }
        return null;
    }

    static SSLContext context(Context c) throws GeneralSecurityException, IOException {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        char[] pw = "local".toCharArray(); // in-memory only
        ks.setKeyEntry("tv", KeyFactory.getInstance("EC").generatePrivate(
                new PKCS8EncodedKeySpec(Files.readAllBytes(file(c, "tls.key").toPath()))), pw,
                new Certificate[]{certificate(c)});
        KeyManagerFactory k = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        k.init(ks, pw);
        SSLContext s = SSLContext.getInstance("TLS");
        s.init(k.getKeyManagers(), null, null);
        return s;
    }
}
