package io.github.kanishksachdeva.continuewatching;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class PosterLoaderLimitsTest {
    @Test
    public void chunkSizeAcceptsNormalAndRejectsOversizedOrOverflowing() throws Exception {
        assertEquals(5L, PosterLoader.parseChunkSize("5;ext=1", 0));
        assertEquals(0L, PosterLoader.parseChunkSize("0", 0));
        assertChunkRejected("ffffffff");
        assertChunkRejected("10000000000000000");
        assertChunkRejected("2", 4 * 1024 * 1024 - 1);
        assertChunkRejected("zz");
    }

    @Test
    public void unknownLengthReadStopsAtFourMebibytes() throws Exception {
        InputStream endless = new InputStream() {
            @Override public int read() { return 0; }
            @Override public int read(byte[] b, int off, int len) {
                java.util.Arrays.fill(b, off, off + len, (byte) 0);
                return len;
            }
        };
        try {
            PosterLoader.readBounded(endless);
            fail("expected image too large");
        } catch (IOException expected) {
            // expected
        }
    }

    @Test
    public void boundedReadKeepsPayloadUnderLimit() throws Exception {
        byte[] data = new byte[1024];
        assertEquals(1024, PosterLoader.readBounded(new ByteArrayInputStream(data)).length);
    }

    private static void assertChunkRejected(String line) throws Exception {
        assertChunkRejected(line, 0);
    }

    private static void assertChunkRejected(String line, int used) throws Exception {
        try {
            PosterLoader.parseChunkSize(line, used);
            fail("expected rejection for " + line);
        } catch (IOException expected) {
            // expected
        }
    }
}
