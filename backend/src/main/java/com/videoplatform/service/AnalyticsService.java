package com.videoplatform.service;

import com.videoplatform.dto.AnalyticsResponse;
import com.videoplatform.dto.VideoResponse;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Views, likes and subscribers of one account's channel. */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int TOP = 5;

    private final JdbcClient jdbc;
    private final VideoService videos;

    AnalyticsService(JdbcClient jdbc, VideoService videos) {
        this.jdbc = jdbc;
        this.videos = videos;
    }

    /**
     * @param zoneName the viewer's time zone, which decides where a day begins; UTC when unknown
     * @param period 30 for a month; anything else gives a week
     */
    public AnalyticsResponse forChannel(Long userId, String zoneName, int period) {
        int length = period == 30 ? 30 : 7;
        // only region names: the database reads offsets such as "+05:00" the other way round
        ZoneId zone = ZoneId.of(ZoneId.getAvailableZoneIds().contains(zoneName) ? zoneName : "UTC");
        LocalDate first = LocalDate.now(zone).minusDays(length - 1);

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

        List<AnalyticsResponse.Day> days = IntStream.range(0, length)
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
                days,
                topVideos(userId, from));
    }

    private record Counts(Long id, long recent, long total, long likes) {
    }

    /** By views in the chosen days, then by all views. Videos not watched in those days are left out. */
    private List<AnalyticsResponse.TopVideo> topVideos(Long userId, OffsetDateTime from) {
        List<Counts> top = jdbc.sql("""
                        select v.id,
                            count(*) filter (where w.viewed_at >= :from) as recent,
                            count(*) as total,
                            (select count(*) from video_likes l where l.video_id = v.id) as likes
                        from videos v join video_views w on w.video_id = v.id
                        where v.uploaded_by = :user
                        group by v.id having count(*) filter (where w.viewed_at >= :from) > 0
                        order by recent desc, total desc, v.id desc limit :limit""")
                .param("from", from)
                .param("user", userId)
                .param("limit", TOP)
                .query((row, n) -> new Counts(row.getLong("id"), row.getLong("recent"), row.getLong("total"),
                        row.getLong("likes")))
                .list();
        var details = videos.listed(top.stream().map(Counts::id).toList()).stream()
                .collect(Collectors.toMap(VideoResponse::id, Function.identity()));
        return top.stream()
                .map(counts -> {
                    VideoResponse video = details.get(counts.id());
                    return new AnalyticsResponse.TopVideo(video.id(), video.title(), video.thumbnailUrl(),
                            video.durationSeconds(), counts.recent(), counts.total(), counts.likes());
                })
                .toList();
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
