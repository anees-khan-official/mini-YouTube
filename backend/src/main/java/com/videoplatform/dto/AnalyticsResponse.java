package com.videoplatform.dto;

import java.time.LocalDate;
import java.util.List;

/** Numbers about your own channel. {@code days} holds the last seven days, oldest first. */
public record AnalyticsResponse(long totalViews, long totalLikes, long totalSubscribers, long videoCount,
        List<Day> days) {

    public record Day(LocalDate date, long views, long likes) {
    }
}
