package com.videoplatform.service;

import com.videoplatform.dto.AnalyticsResponse;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Views, likes and subscribers of one account's channel. */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int DAYS = 7;

    private final JdbcClient jdbc;

    AnalyticsService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param zoneName the viewer's time zone, which decides where a day begins; UTC when unknown
     */
    public AnalyticsResponse forChannel(Long userId, String zoneName) {
        // only region names: the database reads offsets such as "+05:00" the other way round
        ZoneId zone = ZoneId.of(ZoneId.getAvailableZoneIds().contains(zoneName) ? zoneName : "UTC");
        LocalDate first = LocalDate.now(zone).minusDays(DAYS - 1);

        OffsetDateTime from = first.atStartOfDay(zone).toOffsetDateTime();
        Map<LocalDate, Long> views = perDay("""
                select cast(w.viewed_at at time zone :zone as date) as day, count(*) as total
                from video_views w join videos v on v.id = w.video_id
                where v.uploaded_by = :user and w.viewed_at >= :from
                group by 1""", userId, zone, from);
        // a like that was taken back is gone, so these are the likes that still stand
        Map<LocalDate, Long> likes = perDay("""
                select cast(l.created_at at time zone :zone as date) as day, count(*) as total
                from video_likes l join videos v on v.id = l.video_id
                where v.uploaded_by = :user and l.created_at >= :from
                group by 1""", userId, zone, from);

        List<AnalyticsResponse.Day> days = IntStream.range(0, DAYS)
                .mapToObj(first::plusDays)
                .map(day -> new AnalyticsResponse.Day(day, views.getOrDefault(day, 0L), likes.getOrDefault(day, 0L)))
                .toList();
        return new AnalyticsResponse(
                count("select count(*) from video_views w join videos v on v.id = w.video_id where v.uploaded_by = :user",
                        userId),
                count("select count(*) from video_likes l join videos v on v.id = l.video_id where v.uploaded_by = :user",
                        userId),
                count("select count(*) from subscriptions where channel_id = :user", userId),
                count("select count(*) from videos where uploaded_by = :user", userId),
                days);
    }

    private Map<LocalDate, Long> perDay(String sql, Long userId, ZoneId zone, OffsetDateTime from) {
        Map<LocalDate, Long> totals = new HashMap<>();
        jdbc.sql(sql)
                .param("zone", zone.getId())
                .param("user", userId)
                .param("from", from)
                .query(row -> {
                    totals.put(row.getObject("day", LocalDate.class), row.getLong("total"));
                });
        return totals;
    }

    private long count(String sql, Long userId) {
        return jdbc.sql(sql).param("user", userId).query(Long.class).single();
    }
}
