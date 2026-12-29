package io.github.jain05vaibhav.previewrows;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.jain05vaibhav.previewrows.PreviewModels.CardItem;
import io.github.jain05vaibhav.previewrows.PreviewModels.ChannelRow;

final class PublisherRows {
    static String label(ChannelRow row) {
        return row.appLabel.isEmpty() ? row.packageName : row.appLabel;
    }

    static List<ChannelRow> group(List<ChannelRow> rows, Set<String> hidden, Set<String> first) {
        Map<String, List<ChannelRow>> groups = new LinkedHashMap<>();
        for (ChannelRow row : rows) {
            if (row.packageName.isEmpty() || !hidden.contains(row.packageName)) {
                String key = row.packageName.isEmpty() ? ":" + row.channelId : row.packageName;
                groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row);
            }
        }
        List<ChannelRow> result = new ArrayList<>();
        for (List<ChannelRow> channels : groups.values()) {
            ChannelRow head = channels.get(0);
            if (head.packageName.isEmpty()) {
                result.add(head);
                continue;
            }
            // Interleave channels so a long first channel cannot crowd out the rest.
            List<CardItem> items = new ArrayList<>();
            List<ChannelRow> active = new ArrayList<>(channels);
            for (int i = 0; !active.isEmpty(); i++) {
                final int index = i;
                active.removeIf(row -> row.items.size() <= index);
                for (ChannelRow channel : active) items.add(channel.items.get(i));
            }
            result.add(new ChannelRow(head.channelId, head.packageName, head.appLabel,
                    "", label(head), head.browsable, items));
        }
        result.sort((a, b) -> Boolean.compare(first.contains(b.packageName), first.contains(a.packageName)));
        return result;
    }
}
