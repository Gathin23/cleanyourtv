package io.github.kanishksachdeva.continuewatching;

import java.net.InetAddress;
import java.net.UnknownHostException;

/** Filters loopback, private, link-local and other non-public addresses for poster downloads. */
final class PrivateAddress {
    private PrivateAddress() {}

    static boolean blocked(InetAddress address) {
        byte[] b = address.getAddress();
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isMulticastAddress() || address.isSiteLocalAddress()) return true;
        if (b.length == 4) {
            int first = b[0] & 255, second = b[1] & 255;
            if (first == 0) return true;
            if (first == 100 && second >= 64 && second <= 127) return true;
            return first == 198 && (second == 18 || second == 19);
        }
        if (b.length == 16) {
            boolean mapped = true;
            for (int i = 0; i < 10; i++) if (b[i] != 0) { mapped = false; break; }
            if (mapped && (b[10] & 255) == 255 && (b[11] & 255) == 255) {
                try {
                    return blocked(InetAddress.getByAddress(
                            new byte[] { b[12], b[13], b[14], b[15] }));
                } catch (UnknownHostException ignored) { return true; }
            }
            return (b[0] & 0xfe) == 0xfc;
        }
        return true;
    }
}
