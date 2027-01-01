package home.phoneremote;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Who is connected to one app's servers, from the lines of /proc/net/tcp and tcp6. */
final class Sockets {
    static final class Peer {
        final int port;
        final String address;

        Peer(int port, String address) {
            this.port = port;
            this.address = address;
        }
    }

    private Sockets() {}

    /** Established connections that came in to a port this uid listens on. What the app itself opens is left out. */
    static List<Peer> inbound(List<String> lines, String uid) {
        Set<Integer> listening = new HashSet<>();
        for (String l : lines) {
            String[] f = l.trim().split("\\s+");
            if (f.length > 7 && f[7].equals(uid) && f[3].equals("0A")) listening.add(port(f[1]));
        }
        List<Peer> out = new ArrayList<>();
        for (String l : lines) {
            String[] f = l.trim().split("\\s+");
            // An accepted socket can show uid 0 or the app's; the port says whose it is either way.
            if (f.length > 7 && f[3].equals("01") && listening.contains(port(f[1]))) {
                String a = address(f[2].substring(0, f[2].indexOf(':')));
                if (!a.equals("127.0.0.1") && !a.equals("::1")) out.add(new Peer(port(f[1]), a));
            }
        }
        return out;
    }

    private static int port(String s) { return Integer.parseInt(s.substring(s.indexOf(':') + 1), 16); }

    /** The kernel prints addresses as little-endian 32-bit words. IPv4 inside IPv6 comes back as IPv4. */
    static String address(String hex) {
        byte[] b = new byte[hex.length() / 2];
        for (int i = 0; i < b.length; i++) {
            int from = (i / 4) * 4 + 3 - i % 4;
            b[i] = (byte) Integer.parseInt(hex.substring(from * 2, from * 2 + 2), 16);
        }
        try {
            String s = InetAddress.getByAddress(b).getHostAddress();
            int scope = s.indexOf('%');
            return scope < 0 ? s : s.substring(0, scope);
        } catch (UnknownHostException e) {
            return "?";
        }
    }
}
