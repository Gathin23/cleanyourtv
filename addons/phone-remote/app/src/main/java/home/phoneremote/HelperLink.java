package home.phoneremote;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** The app's end of the key helper: connects to it, and starts it when it isn't running. */
final class HelperLink {
    private final Context context;
    private final SharedPreferences prefs;
    private Socket socket;
    private BufferedReader in;
    private OutputStream out;
    volatile String lastError = "";

    HelperLink(Context c) {
        context = c;
        prefs = c.getSharedPreferences("helper", Context.MODE_PRIVATE);
    }

    private String secret() {
        String s = prefs.getString("secret", null);
        if (s == null) {
            s = Proof.nonce() + Proof.nonce();
            prefs.edit().putString("secret", s).commit();
        }
        return s;
    }

    private void connect() throws IOException {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", Helper.PORT), 1000);
            s.setSoTimeout(3000);
            s.setTcpNoDelay(true);
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            OutputStream o = s.getOutputStream();
            String ours = Proof.nonce();
            o.write((ours + "\n").getBytes(StandardCharsets.UTF_8));
            String[] a = String.valueOf(r.readLine()).split(" ");
            if (a.length != 2 || !Proof.same(a[1], Proof.of(secret(), "helper", ours, a[0]))) {
                throw new IOException("not our helper");
            }
            o.write((Proof.of(secret(), "app", ours, a[0]) + "\n").getBytes(StandardCharsets.UTF_8));
            s.setSoTimeout(35_000);
            socket = s;
            in = r;
            out = o;
        } catch (IOException e) {
            s.close();
            throw e;
        }
    }

    private void drop() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        socket = null;
    }

    /** One command, over the open connection or a new one. Null when there is no helper. */
    synchronized String send(String command) {
        for (int i = 0; i < 2; i++) {
            try {
                if (socket == null) connect();
                out.write((command + "\n").getBytes(StandardCharsets.UTF_8));
                String r = in.readLine();
                if (r != null) return r;
            } catch (IOException e) {
                lastError = String.valueOf(e.getMessage());
            }
            drop();
        }
        return null;
    }

    boolean alive() { return ("ok " + context.getApplicationInfo().sourceDir).equals(send("ping")); }

    /**
     * Starts the helper through the TV's own ADB, over loopback. Android stops the helper together with ADB, so
     * ADB stays on while the remote is in use and closeAdb() ends both. A start that fails closes ADB at once.
     */
    synchronized boolean open() {
        if (alive()) return true;
        send("quit"); // one from before an update, if any
        drop();
        ContentResolver r = context.getContentResolver();
        try {
            if (!adbOn()) Settings.Global.putInt(r, Settings.Global.ADB_ENABLED, 1);
            String apk = context.getApplicationInfo().sourceDir;
            String cmd = "export PR_SECRET=" + secret() + " CLASSPATH='" + apk + "'; "
                    + "setsid app_process /system/bin --nice-name=phoneremote_keys home.phoneremote.Helper "
                    + "</dev/null >/dev/null 2>&1 & sleep 1; echo started";
            IOException last = null;
            for (int i = 0; i < 20; i++) {
                try {
                    Adb.shell(5555, cmd);
                    last = null;
                    break;
                } catch (IOException e) {
                    last = e;
                    Thread.sleep(500);
                }
            }
            if (last != null) throw last;
            for (int i = 0; i < 20 && !alive(); i++) Thread.sleep(500);
        } catch (IOException | SecurityException e) {
            lastError = String.valueOf(e.getMessage());
            Log.w("PhoneRemote", "helper", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        boolean up = alive();
        if (!up) closeAdb();
        return up;
    }

    boolean adbOn() {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
    }

    synchronized void closeAdb() {
        drop();
        try {
            Settings.Global.putInt(context.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
        } catch (SecurityException e) {
            lastError = String.valueOf(e.getMessage());
        }
    }
}
