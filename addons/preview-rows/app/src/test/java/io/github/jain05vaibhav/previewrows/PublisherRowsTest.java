package io.github.jain05vaibhav.previewrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
import io.github.jain05vaibhav.previewrows.PreviewModels.CardItem;
import io.github.jain05vaibhav.previewrows.PreviewModels.ChannelRow;

public class PublisherRowsTest {
    private ChannelRow row(long id, String pkg) {
        return new ChannelRow(id, pkg, "Same label", "", "Channel", true, Arrays.asList(
                new CardItem(id, pkg, "", "", null, null, 0, 0),
                new CardItem(id + 10, pkg, "", "", null, null, 0, 1)));
    }

    @Test public void priorityAndGroupingUsePackageIdentityBeforeCapping() {
        List<ChannelRow> rows = Arrays.asList(row(1, "a"), row(2, "b"), row(3, "b"), row(4, "c"));
        List<ChannelRow> result = PreviewLogic.capRows(PublisherRows.group(rows,
                Collections.singleton("c"), Collections.singleton("b")), 2);
        assertEquals(2, result.size());
        assertEquals("b", result.get(0).packageName);
        assertEquals("Same label", result.get(0).headerLabel);
        assertEquals(3, result.get(0).items.get(1).id);
        assertEquals("a", result.get(1).packageName);
    }

    @Test public void hiddenAppsDoNotMergeUnknownPublishers() {
        List<ChannelRow> result = PublisherRows.group(Arrays.asList(row(1, ""), row(2, ""), row(3, "a")),
                Collections.singleton("a"), Collections.emptySet());
        assertEquals(2, result.size());
        assertEquals("Channel", result.get(0).headerLabel);
    }
}
