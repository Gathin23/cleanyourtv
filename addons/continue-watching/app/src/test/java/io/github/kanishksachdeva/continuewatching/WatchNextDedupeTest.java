package io.github.kanishksachdeva.continuewatching;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WatchNextDedupeTest {
    private static WatchNextItem item(String title, String intentUri, long engagement, long position) {
        return new WatchNextItem(1L, title, null, "com.example.app", "Example", intentUri,
                null, null, engagement, position, 3600_000L, 1);
    }

    @Test
    public void samePackageAndTitleWithDifferentDeepLinksCollapseToOneRow() {
        WatchNextItem older = item("Show Name", "intent://watch/ep1", 100L, 1000L);
        WatchNextItem newer = item("show name", "intent://watch/ep2", 200L, 2000L);
        assertEquals(WatchNextRepository.dedupeKey(older), WatchNextRepository.dedupeKey(newer));
        assertTrue(WatchNextRepository.better(newer, older));
        assertFalse(WatchNextRepository.better(older, newer));
    }

    @Test
    public void sameTitleFromDifferentAppsStaysSeparate() {
        WatchNextItem first = item("Show Name", "intent://a", 100L, 1000L);
        WatchNextItem second = new WatchNextItem(2L, "Show Name", null, "com.other.app", "Other",
                "intent://b", null, null, 200L, 2000L, 3600_000L, 1);
        assertFalse(WatchNextRepository.dedupeKey(first).equals(WatchNextRepository.dedupeKey(second)));
    }

    @Test
    public void equalEngagementFallsBackToFurtherProgress() {
        WatchNextItem behind = item("Show Name", null, 500L, 1500L);
        WatchNextItem ahead = item("Show Name", null, 500L, 2500L);
        assertTrue(WatchNextRepository.better(ahead, behind));
    }

    @Test
    public void selectCollapsesDuplicateTitlesAndKeepsNewest() {
        WatchNextItem older = item("Show Name", "intent://ep1", 100L, 1000L);
        WatchNextItem newer = item("Show Name", "intent://ep2", 300L, 2000L);
        java.util.List<WatchNextItem> result = WatchNextRepository.select(
                java.util.Arrays.asList(older, newer));
        assertEquals(1, result.size());
        assertEquals("intent://ep2", result.get(0).intentUri);
    }
}
