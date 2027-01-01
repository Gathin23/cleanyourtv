package home.phoneremote;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs as the adb shell user, which Android lets press keys. It listens on the TV's loopback address only,
 * talks only to our app, and understands a handful of fixed commands: it is not a shell.
 */
public final class Helper {
    static final int PORT = 47811;
    static final String SHARE_PKG = "io.github.jqssun.airplay";
    private static Object input;
    private static Method inject;

    public static void main(String[] args) throws Exception {
        String secret = System.getenv("PR_SECRET"), apk = System.getenv("CLASSPATH");
        if (secret == null || secret.length() != 64) System.exit(2);
        Class<?> im = Class.forName("android.hardware.input.InputManager");
        input = im.getMethod("getInstance").invoke(null);
        inject = im.getMethod("injectInputEvent", InputEvent.class, int.class);
        try (ServerSocket server = new ServerSocket(PORT, 2, InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(10 * 60_000);
            while (true) {
                try (Socket s = server.accept()) {
                    s.setSoTimeout(3000);
                    serve(s, secret);
                } catch (SocketTimeoutException e) {
                    if (apk != null && !new File(apk).exists()) return; // the app was removed or updated
                } catch (IOException | RuntimeException ignored) {
                    // one bad connection never stops the helper
                }
            }
        }
    }

    private static void serve(Socket s, String secret) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(s.getOutputStream(), false);
        String theirs = line(in), ours = Proof.nonce();
        if (theirs == null || theirs.length() != 32) return;
        out.print(ours + " " + Proof.of(secret, "helper", theirs, ours) + "\n");
        out.flush();
        if (!Proof.same(line(in), Proof.of(secret, "app", theirs, ours))) return;
        s.setSoTimeout(0);
        for (String cmd; (cmd = line(in)) != null; ) {
            String r;
            try {
                r = run(cmd);
            } catch (Exception e) {
                r = "error";
            }
            out.print(r + "\n");
            out.flush();
            if (cmd.equals("quit")) System.exit(0);
        }
    }

    private static String line(BufferedReader in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) >= 0; b.append((char) c)) {
            if (c == '\n') return b.toString();
            if (b.length() > 2000) throw new IOException("long line");
        }
        return null;
    }

    private static String run(String cmd) throws Exception {
        if (cmd.startsWith("key ")) {
            int code = Integer.parseInt(cmd.substring(4));
            if (!Keys.allowed(code)) return "refused";
            return press(code) ? "ok" : "error";
        }
        if (cmd.matches("share on [0-9.]{7,15} [a-z0-9-]{1,63}")) {
            String[] a = cmd.split(" ");
            if (shareOn(a[2], a[3])) return "ok";
            shareOff(); // never leave a receiver running that might not ask for a PIN
            return "error";
        }
        if (cmd.startsWith("text ")) return text(cmd.substring(5)) ? "ok" : "error";
        switch (cmd) {
            case "ping": // which build this is, so an updated app can replace an old helper
                return "ok " + System.getenv("CLASSPATH");
            case "quit":
                return "ok";

            case "share off":
                return shareOff() ? "ok" : "error";
            case "share?":
                return guardState;
            default:
                return "refused";
        }
    }

    /** off, no (open, nobody on it), yes (the phone is on it) or cut (a stranger came, so it was closed). */
    private static volatile String guardState = "off";
    private static volatile Thread guard;

    /** Opens the receiver only once it has confirmed that it will ask for a PIN, and watches who comes in. */
    private static synchronized boolean shareOn(String phone, String name) throws IOException, InterruptedException {
        guard = null;
        if (!exec("pm", "enable", "--user", "0", SHARE_PKG)) return false;
        exec("am", "force-stop", SHARE_PKG);
        String uid = null;
        for (String l : read("pm", "list", "packages", "-U", SHARE_PKG).split("\n")) {
            if (l.startsWith("package:" + SHARE_PKG + " uid:")) uid = l.substring(l.lastIndexOf(':') + 1).trim();
        }
        if (uid == null || !setting("require_pin", "true") || !setting("boot_auto_start", "false")
                || !setting("auto_start", "true") || !setting("server_name", name)) return false;
        String owner = uid;
        guardState = "no";
        guard = new Thread(() -> watch(phone, owner), "guard");
        guard.start(); // before the receiver, so there is no moment without it
        return exec("am", "start", "--user", "0", "-n", SHARE_PKG + "/.MainActivity");
    }

    private static synchronized boolean shareOff() throws IOException, InterruptedException {
        guard = null;
        if (!guardState.equals("cut")) guardState = "off";
        exec("am", "force-stop", SHARE_PKG);
        return exec("pm", "disable-user", "--user", "0", SHARE_PKG);
    }

    private static void watch(String phone, String uid) {
        Guard g = new Guard(phone, Helper::mac);
        while (guard == Thread.currentThread()) {
            boolean ok;
            try {
                List<String> lines = new ArrayList<>();
                for (String f : new String[]{"/proc/net/tcp", "/proc/net/tcp6"}) {
                    lines.addAll(Files.readAllLines(Paths.get(f)));
                }
                ok = g.check(Sockets.inbound(lines, uid), SystemClock.elapsedRealtime());
            } catch (IOException | RuntimeException e) {
                ok = false; // can't see who is connected: close
            }
            if (!ok) {
                guardState = "cut";
                try { shareOff(); } catch (IOException | InterruptedException ignored) { }
                return;
            }
            guardState = g.phoneConnected ? "yes" : "no";
            SystemClock.sleep(300);
        }
    }

    private static String mac(String address) {
        try {
            for (String l : read("ip", "neigh", "show").split("\n")) {
                String[] w = l.split(" ");
                if (!w[0].equals(address)) continue;
                for (int i = 1; i + 1 < w.length; i++) if (w[i].equals("lladdr")) return w[i + 1];
            }
        } catch (IOException | InterruptedException ignored) {
        }
        return null;
    }

    private static boolean setting(String key, String value) throws IOException, InterruptedException {
        return read("am", "broadcast", "--user", "0", "--include-stopped-packages", "-n", SHARE_PKG + "/.SettingsReceiver",
                "-a", SHARE_PKG + ".SET_SETTING", "--es", "key", key, "--es", "value", value)
                .contains("data=\"" + key + "=" + value + "\"");
    }

    private static String read(String... c) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        StringBuilder s = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null && s.length() < 20_000; ) s.append(l).append('\n');
        }
        p.waitFor();
        return s.toString();
    }

    private static boolean press(int code) throws ReflectiveOperationException {
        long t = SystemClock.uptimeMillis();
        return send(event(t, t, KeyEvent.ACTION_DOWN, code)) & send(event(t, t + 20, KeyEvent.ACTION_UP, code));
    }

    private static KeyEvent event(long down, long at, int action, int code) {
        return new KeyEvent(down, at, action, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0,
                InputDevice.SOURCE_KEYBOARD | InputDevice.SOURCE_DPAD);
    }

    private static boolean send(InputEvent e) throws ReflectiveOperationException {
        return (Boolean) inject.invoke(input, e, 0);
    }

    /**
     * For apps that draw their own keyboard: letters and digits as key presses. Latin only, which is what Android
     * maps. Never a space or Enter: with no text field selected, those press whatever button is.
     */
    private static boolean text(String s) throws ReflectiveOperationException {
        if (!s.matches("[A-Za-z0-9]+")) return false;
        KeyEvent[] all = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(s.toCharArray());
        if (all == null) return false;
        for (KeyEvent e : all) if (!send(e)) return false;
        return true;
    }

    private static boolean exec(String... c) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(c).redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
        if (!p.waitFor(15, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            return false;
        }
        return p.exitValue() == 0;
    }
}
