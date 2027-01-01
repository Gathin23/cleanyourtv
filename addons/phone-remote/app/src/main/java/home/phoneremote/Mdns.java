package home.phoneremote;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;

/** Answers "who is muller-tv.local?" on the home network, so the remote's address survives a new IP. */
final class Mdns extends Thread {
    private static final int PORT = 5353, TTL = 120;
    private final String host;
    private final Inet4Address address;
    private volatile MulticastSocket socket;

    Mdns(String host, Inet4Address address) {
        super("mdns");
        this.host = host;
        this.address = address;
        setDaemon(true);
    }

    void close() {
        MulticastSocket s = socket;
        socket = null;
        if (s != null) s.close();
    }

    @Override public void run() {
        try (MulticastSocket s = new MulticastSocket(null)) {
            socket = s;
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(PORT));
            InetAddress group = InetAddress.getByName("224.0.0.251");
            NetworkInterface nic = NetworkInterface.getByInetAddress(address);
            s.setNetworkInterface(nic);
            s.joinGroup(new InetSocketAddress(group, PORT), nic);
            s.setTimeToLive(255);
            byte[] reply = answer(host, address.getAddress());
            s.send(new DatagramPacket(reply, reply.length, group, PORT));
            byte[] buf = new byte[1500];
            while (socket != null) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                s.receive(p);
                if (asks(buf, p.getLength(), host)) s.send(new DatagramPacket(reply, reply.length, group, PORT));
            }
        } catch (IOException e) {
            if (socket != null) android.util.Log.w("PhoneRemote", "mdns", e);
        }
    }

    /** Whether a DNS query packet asks for host. Names in questions may be compressed; those are followed. */
    static boolean asks(byte[] b, int len, String host) {
        if (len < 12 || (b[2] & 0x80) != 0) return false;
        int count = u16(b, 4), at = 12;
        for (int q = 0; q < count && q < 32; q++) {
            StringBuilder name = new StringBuilder();
            int p = at, end = -1, hops = 0;
            while (true) {
                if (p >= len) return false;
                int n = b[p] & 255;
                if (n == 0) { if (end < 0) end = p + 1; break; }
                if ((n & 0xC0) == 0xC0) {
                    if (p + 1 >= len || ++hops > 8) return false;
                    if (end < 0) end = p + 2;
                    p = u16(b, p) & 0x3FFF;
                    continue;
                }
                if (n > 63 || p + 1 + n > len || name.length() > 255) return false;
                if (name.length() > 0) name.append('.');
                name.append(new String(b, p + 1, n, StandardCharsets.UTF_8));
                p += n + 1;
            }
            if (end + 4 > len) return false;
            int type = u16(b, end);
            if (host.equalsIgnoreCase(name.toString()) && (type == 1 || type == 28 || type == 255)) return true;
            at = end + 4;
        }
        return false;
    }

    private static int u16(byte[] b, int i) { return (b[i] & 255) << 8 | (b[i + 1] & 255); }

    /** An A record, and an NSEC saying there is nothing else, so phones don't wait for an IPv6 answer. */
    static byte[] answer(String host, byte[] ip) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(), nameBytes = new ByteArrayOutputStream();
        for (String l : host.split("\\.")) {
            byte[] x = l.getBytes(StandardCharsets.UTF_8);
            nameBytes.write(x.length);
            nameBytes.write(x);
        }
        nameBytes.write(0);
        byte[] name = nameBytes.toByteArray();
        DataOutputStream o = new DataOutputStream(bytes);
        o.writeShort(0);
        o.writeShort(0x8400);
        o.writeShort(0);
        o.writeShort(1);
        o.writeShort(0);
        o.writeShort(1);
        o.write(name);
        o.writeShort(1);
        o.writeShort(0x8001);
        o.writeInt(TTL);
        o.writeShort(4);
        o.write(ip);
        o.write(name);
        o.writeShort(47);
        o.writeShort(0x8001);
        o.writeInt(TTL);
        o.writeShort(name.length + 3);
        o.write(name);
        o.writeByte(0);
        o.writeByte(1);
        o.writeByte(0x40);
        return bytes.toByteArray();
    }
}
