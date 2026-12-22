package io.github.kanishksachdeva.continuewatching;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WatchNextRepositoryTest {
    private static final long DAY = 24L * 60L * 60L * 1000L;
    private static final long NOW = 1_800_000_000_000L;

    private static WatchNextItem item(long id, String title, long engagement, long position,
            long duration, int type, boolean progress) {
        return new WatchNextItem(id, title, null, "com.example.app", "Example", null,
                null, null, engagement, position, duration, type,
                progress ? 1 : 0, progress ? 1 : 0);
    }

    @Test
    public void finishedRowAtNinetySixPercentIsLeftOut() {
        assertFalse(WatchNextRepository.keepRow(NOW, 960, 1000, NOW));
    }

    @Test
    public void exactlyNinetyFivePercentIsKept() {
        assertTrue(WatchNextRepository.keepRow(NOW, 950, 1000, NOW));
    }

    @Test
    public void rowOlderThanNinetyDaysIsLeftOut() {
        assertFalse(WatchNextRepository.keepRow(NOW - 91 * DAY, 100, 1000, NOW));
    }

    @Test
    public void rowExactlyNinetyDaysOldIsKept() {
        assertTrue(WatchNextRepository.keepRow(NOW - 90 * DAY, 100, 1000, NOW));
    }

    @Test
    public void unknownDurationIsKept() {
        assertTrue(WatchNextRepository.keepRow(NOW, 500, 0, NOW));
    }

    @Test
    public void zeroPositionWithKnownDurationIsKept() {
        assertTrue(WatchNextRepository.keepRow(NOW, 0, 1000, NOW));
    }

    @Test
    public void selectPutsInProgressFirstThenNewestEngagement() {
        WatchNextItem next = item(1, "Next Up", NOW, 0, 1000, 2, false);
        WatchNextItem oldProgress = item(2, "Old Progress", NOW - DAY, 100, 1000, 1, false);
        WatchNextItem newProgress = item(3, "New Progress", NOW, 100, 1000, 1, false);
        List<WatchNextItem> result = WatchNextRepository.select(
                java.util.Arrays.asList(next, oldProgress, newProgress));
        assertEquals("New Progress", result.get(0).title);
        assertEquals("Old Progress", result.get(1).title);
        assertEquals("Next Up", result.get(2).title);
    }

    @Test
    public void selectBreaksEngagementTiesByTitle() {
        WatchNextItem beta = item(1, "Beta", NOW, 100, 1000, 1, false);
        WatchNextItem alpha = item(2, "Alpha", NOW, 100, 1000, 1, false);
        List<WatchNextItem> result = WatchNextRepository.select(
                java.util.Arrays.asList(beta, alpha));
        assertEquals("Alpha", result.get(0).title);
        assertEquals("Beta", result.get(1).title);
    }

    @Test
    public void selectCapsTheListAtEightNewestRows() {
        List<WatchNextItem> items = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            items.add(item(i, "Title " + i, NOW - i, 100, 1000, 1, false));
        }
        List<WatchNextItem> result = WatchNextRepository.select(items);
        assertEquals(8, result.size());
        assertEquals("Title 0", result.get(0).title);
        assertEquals("Title 7", result.get(7).title);
    }

    @Test
    public void negativeAndOverDurationPositionsAreLeftOut() {
        assertFalse(WatchNextRepository.keepRow(NOW, -1, 1000, NOW));
        assertFalse(WatchNextRepository.keepRow(NOW, 1000, 1000, NOW));
        assertFalse(WatchNextRepository.keepRow(NOW, 5000, 1000, NOW));
    }

    @Test
    public void exactTieUsesRowIdDeterministically() {
        WatchNextItem first = item(7, "Same", NOW, 100, 1000, 1, false);
        WatchNextItem second = item(9, "Same", NOW, 100, 1000, 1, false);
        List<WatchNextItem> result = WatchNextRepository.select(
                java.util.Arrays.asList(second, first));
        assertEquals(9, result.get(0).rowId);
    }

    @Test
    public void finishedKnownDurationIsNotInProgressEvenWhenTypeSaysContinue() {
        WatchNextItem finished = item(1, "Finished", NOW, 1000, 1000, 1, false);
        assertFalse(finished.isInProgress());
        WatchNextItem negative = item(2, "Negative", NOW, -5, 1000, 1, false);
        assertFalse(negative.isInProgress());
    }
}
