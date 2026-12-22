package io.github.kanishksachdeva.continuewatching;

import org.junit.Test;

import java.net.InetAddress;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PrivateAddressTest {
    private static InetAddress ip(String hex) throws Exception {
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return InetAddress.getByAddress(bytes);
    }

    private static InetAddress v4(int a, int b, int c, int d) throws Exception {
        return InetAddress.getByAddress(new byte[] { (byte) a, (byte) b, (byte) c, (byte) d });
    }

    @Test
    public void blocksPrivateAndLocalIpv4Ranges() throws Exception {
        assertTrue(PrivateAddress.blocked(v4(127, 0, 0, 1)));
        assertTrue(PrivateAddress.blocked(v4(10, 1, 2, 3)));
        assertTrue(PrivateAddress.blocked(v4(172, 16, 0, 1)));
        assertTrue(PrivateAddress.blocked(v4(192, 168, 1, 10)));
        assertTrue(PrivateAddress.blocked(v4(169, 254, 1, 1)));
        assertTrue(PrivateAddress.blocked(v4(100, 64, 0, 1)));
        assertTrue(PrivateAddress.blocked(v4(0, 0, 0, 0)));
        assertTrue(PrivateAddress.blocked(v4(224, 0, 0, 1)));
    }

    @Test
    public void allowsPublicIpv4Addresses() throws Exception {
        assertFalse(PrivateAddress.blocked(v4(8, 8, 8, 8)));
        assertFalse(PrivateAddress.blocked(v4(1, 1, 1, 1)));
        assertFalse(PrivateAddress.blocked(v4(151, 101, 1, 1)));
    }

    @Test
    public void blocksIpv6LoopbackAndUniqueLocal() throws Exception {
        assertTrue(PrivateAddress.blocked(ip("00000000000000000000000000000001")));
        assertTrue(PrivateAddress.blocked(ip("fd000000000000000000000000000001")));
        assertTrue(PrivateAddress.blocked(ip("00000000000000000000ffff7f000001")));
        assertFalse(PrivateAddress.blocked(ip("26064700000000000000000000001111")));
    }
}
