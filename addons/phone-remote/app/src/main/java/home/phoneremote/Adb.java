package home.phoneremote;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Just enough of the ADB protocol to run one command on this same TV, over loopback. */
final class Adb {
    private static final int CNXN = 0x4e584e43, OPEN = 0x4e45504f, OKAY = 0x59414b4f, CLSE = 0x45534c43,
            WRTE = 0x45545257, AUTH = 0x48545541;

    private Adb() {}

    static String shell(int port, String command) throws IOException {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 1000);
            s.setSoTimeout(12_000);
            OutputStream out = s.getOutputStream();
            DataInputStream in = new DataInputStream(s.getInputStream());
            send(out, CNXN, 0x01000000, 4096, "host::\0");
            ByteBuffer h = header(in);
            if (h.getInt(0) == AUTH) throw new IOException("the TV asks for an ADB key");
            if (h.getInt(0) != CNXN) throw new IOException("not adb");
            body(in, h);
            send(out, OPEN, 1, 0, "shell:" + command + "\0");
            StringBuilder text = new StringBuilder();
            while (true) {
                h = header(in);
                byte[] b = body(in, h);
                if (h.getInt(0) == WRTE) {
                    text.append(new String(b, StandardCharsets.UTF_8));
                    send(out, OKAY, 1, h.getInt(4), "");
                } else if (h.getInt(0) == CLSE) {
                    return text.toString();
                }
            }
        }
    }

    private static void send(OutputStream out, int cmd, int a, int b, String data) throws IOException {
        byte[] d = data.getBytes(StandardCharsets.UTF_8);
        int sum = 0;
        for (byte x : d) sum += x & 255;
        out.write(ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(cmd).putInt(a).putInt(b).putInt(d.length).putInt(sum).putInt(~cmd).put(d).array());
        out.flush();
    }

    private static ByteBuffer header(DataInputStream in) throws IOException {
        byte[] b = new byte[24];
        in.readFully(b);
        return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static byte[] body(DataInputStream in, ByteBuffer h) throws IOException {
        int n = h.getInt(12);
        if (n < 0 || n > 1 << 20) throw new IOException("size");
        byte[] b = new byte[n];
        in.readFully(b);
        return b;
    }
}
