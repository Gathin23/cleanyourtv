package home.phoneremote;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Lets only the phone that asked for sharing use the receiver. A PIN alone is not enough: a made-up client can
 * skip the receiver's pairing step. Apple devices nearby do look at a receiver briefly to list it, so a stranger
 * on the control port has two seconds; one that opens a picture or event channel has none.
 */
final class Guard {
    static final int CONTROL = 7000;
    static final long LOOK_MS = 2000;

    private final String phone;
    private final UnaryOperator<String> mac;
    private final Map<String, Long> seen = new HashMap<>();
    private final Map<String, String> macs = new HashMap<>();
    private String phoneMac;
    boolean phoneConnected;

    /** mac gives the hardware address of a neighbour on the network, or null. */
    Guard(String phone, UnaryOperator<String> mac) {
        this.phone = phone;
        this.mac = mac;
    }

    /** False when sharing must stop now. */
    boolean check(List<Sockets.Peer> peers, long now) {
        phoneConnected = false;
        Set<String> strangers = new HashSet<>();
        for (Sockets.Peer p : peers) {
            if (isPhone(p.address)) {
                phoneConnected = true;
                continue;
            }
            if (p.port != CONTROL) return false;
            strangers.add(p.address);
            Long first = seen.putIfAbsent(p.address, now);
            if (first != null && now - first >= LOOK_MS) return false;
        }
        seen.keySet().retainAll(strangers);
        return true;
    }

    /** The same phone may arrive over IPv6: then its hardware address is the one the IPv4 address has. */
    private boolean isPhone(String address) {
        if (address.equals(phone)) return true;
        if (address.indexOf(':') < 0) return false;
        if (phoneMac == null) phoneMac = mac.apply(phone);
        String m = macs.get(address);
        if (m == null && (m = mac.apply(address)) != null) macs.put(address, m);
        return phoneMac != null && phoneMac.equals(m);
    }
}
