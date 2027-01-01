package home.phoneremote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class RemoteTest {
    private static final class Mem implements Pairing.Store {
        String s = "";
        @Override public String load() { return s; }
        @Override public void save(String x) { s = x; }
    }

    private static String wrong(String code) { return code.equals("000000") ? "000001" : "000000"; }

    @Test public void aCodePairsOnePhoneOnce() {
        Mem m = new Mem();
        Pairing p = new Pairing(m);
        String c = p.open(0), t = p.pair(c, 1);
        assertNotNull(t);
        assertTrue(p.allowed(t));
        assertFalse("only the hash is stored", m.s.contains(t));
        assertNull("used code", p.pair(c, 2));
        assertTrue("survives a restart", new Pairing(m).allowed(t));
        p.forget(t);
        assertFalse(new Pairing(m).allowed(t));
    }

    @Test public void noCodeUnlessTheScreenIsOpen() {
        Pairing p = new Pairing(new Mem());
        assertNull(p.pair("000000", 0));
        String c = p.open(0);
        p.close();
        assertNull(p.pair(c, 1));
    }

    @Test public void codesExpire() {
        Pairing p = new Pairing(new Mem());
        String c = p.open(0);
        assertNull(p.pair(c, Pairing.CODE_MS));
    }

    @Test public void guessingLocksPairing() {
        Pairing p = new Pairing(new Mem());
        String c = p.open(0);
        for (int i = 0; i < Pairing.MAX_TRIES; i++) assertNull(p.pair(wrong(c), 1));
        assertTrue(p.isLocked());
        assertNull("the right code comes too late", p.pair(c, 1));
        assertNull("no new code either", p.open(Pairing.CODE_MS + 1));
    }

    @Test public void oddTokensAreRefused() {
        Pairing p = new Pairing(new Mem());
        assertFalse(p.allowed(null));
        assertFalse(p.allowed(""));
        assertFalse(p.allowed("0".repeat(64)));
    }

    private static Http read(String s) throws IOException {
        return Http.read(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }

    @Test public void requestsAreParsed() throws IOException {
        Http h = read("POST /api/key?x=1 HTTP/1.1\r\nHost: a\r\nCookie: a=b; __Host-remote=t\r\nContent-Length: 2\r\n\r\n{}");
        assertEquals("/api/key", h.path);
        assertEquals("t", h.cookie("__Host-remote"));
        assertEquals(2, h.body.length);
        assertNull(read(""));
    }

    @Test public void hostileRequestsAreRefused() {
        for (String s : new String[]{"GET /\r\n\r\n", "GET / HTTP/1.1\r\n", "GET / HTTP/1.1\r\nContent-Length: -1\r\n\r\n",
                "GET / HTTP/1.1\r\nContent-Length: 99999\r\n\r\n", "GET / HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n",
                "GET / HTTP/1.1\r\nHost: a\r\nHost: b\r\n\r\n", "GET /" + "a".repeat(5000) + " HTTP/1.1\r\n\r\n",
                "GET / HTTP/1.1\r\n" + "A: b\r\n".repeat(41) + "\r\n"}) {
            assertThrows(s, IOException.class, () -> read(s));
        }
    }

    @Test public void onlyTheHomeNetworkGetsIn() throws IOException {
        assertTrue(Server.local(InetAddress.getByName("192.168.1.50")));
        assertFalse(Server.local(InetAddress.getByName("8.8.8.8")));
        assertFalse(Server.local(InetAddress.getByName("2a06::1")));
    }

    @Test public void onlyListedKeys() {
        assertEquals(19, Keys.code("up"));
        assertEquals(-1, Keys.code("explorer"));
        assertFalse(Keys.allowed(64));
    }

    @Test public void theNameIsAnswered() throws IOException {
        String host = "muller-tv.local";
        byte[] reply = Mdns.answer(host, new byte[]{1, 2, 3, 4});
        assertFalse("answers are not questions", Mdns.asks(reply, reply.length, host));
        byte[] q = new byte[12 + 17 + 4];
        q[5] = 1;
        q[12] = 9;
        System.arraycopy("muller-tv".getBytes(StandardCharsets.UTF_8), 0, q, 13, 9);
        q[22] = 5;
        System.arraycopy("local".getBytes(StandardCharsets.UTF_8), 0, q, 23, 5);
        q[30] = 1;
        q[32] = 1;
        assertTrue(Mdns.asks(q, q.length, host));
        assertFalse(Mdns.asks(q, q.length, "other.local"));
        q[12] = (byte) 0xC0;
        q[13] = 12;
        assertFalse("a name pointing at itself ends", Mdns.asks(q, q.length, host));
    }

    private static String line(String local, String remote, String state, String uid) {
        return " 1: " + local + " " + remote + " " + state + " 0:0 0:0 0 " + uid + " 0";
    }

    @Test public void onlyIncomingConnectionsCount() {
        List<String> l = List.of(line("00000000:1B58", "00000000:0000", "0A", "10075"),
                line("3201A8C0:1B58", "0C01A8C0:D431", "01", "10075"),
                line("3201A8C0:CDEF", "08080808:01BB", "01", "10075"), // the app's own request
                line("3201A8C0:20FB", "0D01A8C0:D431", "01", "10074")); // another app's server
        List<Sockets.Peer> p = Sockets.inbound(l, "10075");
        assertEquals(1, p.size());
        assertEquals("192.168.1.12", p.get(0).address);
        assertEquals(7000, p.get(0).port);
    }

    @Test public void addressesAreRead() {
        assertEquals("192.168.1.12", Sockets.address("0000000000000000FFFF00000C01A8C0"));
        assertEquals("fe80:0:0:0:0:0:0:1", Sockets.address("000080FE000000000000000001000000"));
    }

    private static Guard guard() {
        Map<String, String> macs = Map.of("192.168.1.9", "aa", "fe80::9", "aa", "fe80::8", "bb");
        return new Guard("192.168.1.9", macs::get);
    }

    @Test public void thePhoneMayStayOverEitherProtocol() {
        Guard g = guard();
        List<Sockets.Peer> p = List.of(new Sockets.Peer(7000, "192.168.1.9"), new Sockets.Peer(40000, "fe80::9"));
        for (long t = 0; t < 60_000; t += 300) assertTrue(g.check(p, t));
        assertTrue(g.phoneConnected);
    }

    @Test public void aStrangerIsCutOff() {
        List<Sockets.Peer> look = List.of(new Sockets.Peer(7000, "192.168.1.8"));
        Guard g = guard();
        assertTrue(g.check(look, 0));
        assertTrue("a passing look", g.check(List.of(), 300));
        assertTrue(g.check(look, 5000));
        assertFalse("staying", g.check(look, 7000));
        assertFalse("a picture channel", guard().check(List.of(new Sockets.Peer(40000, "192.168.1.8")), 0));
        assertFalse("IPv6 stranger", guard().check(List.of(new Sockets.Peer(40000, "fe80::8")), 0));
        assertFalse("unknown neighbour", guard().check(List.of(new Sockets.Peer(40000, "2a06::1")), 0));
    }

    @Test public void bothSidesMustKnowTheSecret() {
        assertFalse(Proof.same(Proof.of("a", "app", "1", "2"), Proof.of("b", "app", "1", "2")));
        assertFalse(Proof.same(Proof.of("a", "app", "1", "2"), Proof.of("a", "helper", "1", "2")));
    }
}
