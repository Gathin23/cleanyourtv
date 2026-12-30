package io.github.kanishksachdeva.continuewatching;

import java.util.Locale;

/** Immutable row from the system Watch Next provider. */
public final class WatchNextItem {
    public final long rowId;
    public final String title;
    public final String episodeTitle;
    public final String packageName;
    public final String applicationLabel;
    public final String intentUri;
    public final String internalProviderId;
    public final long lastEngagementTimeUtcMillis;
    public final long lastPlaybackPositionMillis;
    public final long durationMillis;
    public final int watchNextType;
    private final long seasonNumber;
    private final long episodeNumber;

    public WatchNextItem(long rowId, String title, String episodeTitle,
            String packageName, String applicationLabel, String intentUri,
            String internalProviderId,
            long lastEngagementTimeUtcMillis, long lastPlaybackPositionMillis,
            long durationMillis, int watchNextType) {
        this(rowId, title, episodeTitle, packageName, applicationLabel, intentUri,
                internalProviderId, lastEngagementTimeUtcMillis,
                lastPlaybackPositionMillis, durationMillis, watchNextType, 0, 0);
    }

    WatchNextItem(long rowId, String title, String episodeTitle,
            String packageName, String applicationLabel, String intentUri,
            String internalProviderId,
            long lastEngagementTimeUtcMillis, long lastPlaybackPositionMillis,
            long durationMillis, int watchNextType, long seasonNumber, long episodeNumber) {
        this.rowId = rowId;
        this.title = title;
        this.episodeTitle = episodeTitle;
        this.packageName = packageName;
        this.applicationLabel = applicationLabel;
        this.intentUri = intentUri;
        this.internalProviderId = internalProviderId;
        this.lastEngagementTimeUtcMillis = lastEngagementTimeUtcMillis;
        this.lastPlaybackPositionMillis = lastPlaybackPositionMillis;
        this.durationMillis = durationMillis;
        this.watchNextType = watchNextType;
        this.seasonNumber = seasonNumber;
        this.episodeNumber = episodeNumber;
    }

    public boolean isInProgress() {
        if (lastPlaybackPositionMillis < 0) return false;
        if (durationMillis > 0 && lastPlaybackPositionMillis >= durationMillis) return false;
        if (durationMillis > 0 && lastPlaybackPositionMillis > 0) return true;
        return watchNextType == android.media.tv.TvContract.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE;
    }

    public String displayTitle(String seasonEpisodeFormat) {
        String base = title == null ? "" : title;
        if (episodeTitle != null && !episodeTitle.trim().isEmpty()) return base + " · " + episodeTitle.trim();
        if (seasonNumber > 0 && episodeNumber > 0) {
            return base + " · " + String.format(Locale.ROOT, seasonEpisodeFormat, seasonNumber, episodeNumber);
        }
        return base;
    }
}
