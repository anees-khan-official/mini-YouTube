package com.videoplatform.service;

import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.ReportReason;
import com.videoplatform.dto.ReportRequest;
import com.videoplatform.dto.ReportedVideo;
import com.videoplatform.dto.VideoResponse;
import com.videoplatform.entity.Video;
import com.videoplatform.exception.ApiException;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Viewers report a video; admins look at the reports and delete the video or dismiss them. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final int PAGE_SIZE = 20;

    private final JdbcClient jdbc;
    private final Permissions permissions;
    private final VideoService videos;
    private final Admins admins;
    private final ActivityLog activity;

    ReportService(JdbcClient jdbc, VideoService videos, Admins admins, ActivityLog activity,
            Permissions permissions) {
        this.permissions = permissions;
        this.jdbc = jdbc;
        this.videos = videos;
        this.admins = admins;
        this.activity = activity;
    }

    /** A second report of the same video by the same account changes nothing. */
    @Transactional
    public void report(Long videoId, ReportRequest request, Long userId) {
        permissions.require(userId, Permissions.Action.REPORT);
        Video video = videos.visible(videoId, userId);
        if (video.getUploadedBy().getId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot report your own video");
        }
        String details = request.details() == null ? "" : request.details().strip();
        jdbc.sql("""
                        insert into reports (video_id, reporter_id, reason, details)
                        values (:video, :user, :reason, :details) on conflict (video_id, reporter_id) do nothing""")
                .param("video", videoId)
                .param("user", userId)
                .param("reason", request.reason().name())
                .param("details", details.isEmpty() ? null : details, java.sql.Types.VARCHAR)
                .update();
    }

    /** The most reported videos first. */
    public PageResponse<ReportedVideo> open(Long adminId, int page) {
        admins.require(adminId, Permissions.Action.MODERATE);
        int number = Math.max(page, 0);
        long total = jdbc.sql("select count(distinct video_id) from reports where resolved_at is null")
                .query(Long.class).single();
        List<Long> ids = jdbc.sql("""
                        select video_id from reports where resolved_at is null group by video_id
                        order by count(*) desc, max(created_at) desc, video_id limit :limit offset :offset""")
                .param("limit", PAGE_SIZE)
                .param("offset", (long) number * PAGE_SIZE)
                .query(Long.class)
                .list();
        List<ReportedVideo> items = videos.listed(ids).stream()
                .map((VideoResponse video) -> new ReportedVideo(video, reportsOf(video.id())))
                .toList();
        return new PageResponse<>(items, number, PAGE_SIZE, total, (int) ((total + PAGE_SIZE - 1) / PAGE_SIZE));
    }

    /** The video stays; its reports leave the list. */
    @Transactional
    public void dismiss(Long videoId, Long adminId) {
        admins.require(adminId, Permissions.Action.MODERATE);
        jdbc.sql("update reports set resolved_at = now() where video_id = :video and resolved_at is null")
                .param("video", videoId)
                .update();
        activity.record(adminId, "Kept a reported video", "Video " + videoId);
    }

    private List<ReportedVideo.Report> reportsOf(Long videoId) {
        return jdbc.sql("""
                        select r.reason, r.details, r.created_at, u.name from reports r
                        join users u on u.id = r.reporter_id
                        where r.video_id = :video and r.resolved_at is null order by r.id desc limit 50""")
                .param("video", videoId)
                .query((row, n) -> new ReportedVideo.Report(ReportReason.valueOf(row.getString("reason")),
                        row.getString("details"), row.getString("name"),
                        row.getObject("created_at", OffsetDateTime.class).toInstant()))
                .list();
    }
}
