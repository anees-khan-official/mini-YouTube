package com.videoplatform.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Numbers about your own channel. {@code days} holds the last 7 or 30 days, oldest first;
 * {@code topVideos} the most watched ones in that time.
 */
public record AnalyticsResponse(long totalViews, long totalLikes, long totalSubscribers, long videoCount,
        List<Day> days, List<TopVideo> topVideos) {

    public record Day(LocalDate date, long views, long likes) {
    }

    /** views: in the chosen days; totalViews and likes: since the upload. */
    public record TopVideo(Long id, String title, String thumbnailUrl, Long durationSeconds, long views,
            long totalViews, long likes) {
    }
}
