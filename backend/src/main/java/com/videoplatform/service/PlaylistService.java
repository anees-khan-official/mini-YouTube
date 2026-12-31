package com.videoplatform.service;

import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.PlaylistRequest;
import com.videoplatform.dto.PlaylistResponse;
import com.videoplatform.dto.PlaylistSummary;
import com.videoplatform.dto.VideoResponse;
import com.videoplatform.exception.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Named lists of videos. A playlist is private to the account that made it. */
@Service
@Transactional(readOnly = true)
public class PlaylistService {

    private static final int MAX_PLAYLISTS = 100;
    /** The playable videos of playlist p. */
    private static final String VIDEOS = """
             from playlist_videos pv join videos v on v.id = pv.video_id
            where pv.playlist_id = p.id and v.streaming_status = 'AVAILABLE'""";

    private final JdbcClient jdbc;
    private final Permissions permissions;
    private final VideoService videos;

    PlaylistService(JdbcClient jdbc, VideoService videos, Permissions permissions) {
        this.permissions = permissions;
        this.jdbc = jdbc;
        this.videos = videos;
    }

    private record Row(Long id, String name, long count, boolean contains, Long first) {
    }

    /** Newest playlist first. videoId marks the playlists that already hold that video. */
    public List<PlaylistSummary> list(Long userId, Long videoId) {
        return jdbc.sql("select p.id, p.name, (select count(*)" + VIDEOS + ") as total,"
                        + " exists(select 1 from playlist_videos x where x.playlist_id = p.id"
                        + " and x.video_id = :video) as contains,"
                        + " (select pv.video_id" + VIDEOS + " order by pv.added_at, pv.video_id limit 1) as first"
                        + " from playlists p where p.user_id = :user order by p.id desc")
                .param("user", userId)
                .param("video", videoId == null ? 0L : videoId)
                .query((row, n) -> new Row(row.getLong("id"), row.getString("name"), row.getLong("total"),
                        row.getBoolean("contains"), row.getObject("first", Long.class)))
                .list()
                .stream()
                .map(row -> new PlaylistSummary(row.id(), row.name(), row.count(), row.contains(),
                        row.first() == null ? null : videos.listed(List.of(row.first())).get(0).thumbnailUrl()))
                .toList();
    }

    @Transactional
    public PlaylistSummary create(Long userId, PlaylistRequest request) {
        permissions.require(userId, Permissions.Action.PLAYLIST);
        long owned = jdbc.sql("select count(*) from playlists where user_id = :user")
                .param("user", userId).query(Long.class).single();
        if (owned >= MAX_PLAYLISTS) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have " + MAX_PLAYLISTS + " playlists");
        }
        Long id = jdbc.sql("insert into playlists (user_id, name) values (:user, :name) returning id")
                .param("user", userId)
                .param("name", request.name().strip())
                .query(Long.class)
                .single();
        if (request.videoId() != null) {
            add(id, request.videoId(), userId);
        }
        return list(userId, request.videoId()).stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public void rename(Long id, String name, Long userId) {
        int changed = jdbc.sql("update playlists set name = :name where id = :id and user_id = :user")
                .param("name", name.strip()).param("id", id).param("user", userId).update();
        if (changed == 0) {
            throw notFound();
        }
    }

    @Transactional
    public void delete(Long id, Long userId) {
        int removed = jdbc.sql("delete from playlists where id = :id and user_id = :user")
                .param("id", id).param("user", userId).update();
        if (removed == 0) {
            throw notFound();
        }
    }

    /** In the order the videos were added. */
    public PlaylistResponse get(Long id, Long userId, int page, int size) {
        String name = owned(id, userId);
        int number = Math.max(page, 0);
        int length = Math.clamp(size, 1, 100); // a whole list for "play all"
        String from = " from playlist_videos pv join videos v on v.id = pv.video_id"
                + " where pv.playlist_id = :id and v.streaming_status = 'AVAILABLE'";
        long total = jdbc.sql("select count(*)" + from).param("id", id).query(Long.class).single();
        List<Long> ids = jdbc.sql("select pv.video_id" + from
                        + " order by pv.added_at, pv.video_id limit :limit offset :offset")
                .param("id", id)
                .param("limit", length)
                .param("offset", (long) number * length)
                .query(Long.class)
                .list();
        List<VideoResponse> items = videos.listed(ids);
        return new PlaylistResponse(id, name,
                new PageResponse<>(items, number, length, total, (int) ((total + length - 1) / length)));
    }

    @Transactional
    public void add(Long id, Long videoId, Long userId) {
        permissions.require(userId, Permissions.Action.PLAYLIST);
        owned(id, userId);
        videos.visible(videoId, userId);
        jdbc.sql("insert into playlist_videos (playlist_id, video_id) values (:id, :video) on conflict do nothing")
                .param("id", id).param("video", videoId).update();
    }

    @Transactional
    public void remove(Long id, Long videoId, Long userId) {
        owned(id, userId);
        jdbc.sql("delete from playlist_videos where playlist_id = :id and video_id = :video")
                .param("id", id).param("video", videoId).update();
    }

    /** The name, when the playlist is the caller's. Another account's one does not exist for them. */
    private String owned(Long id, Long userId) {
        return jdbc.sql("select name from playlists where id = :id and user_id = :user")
                .param("id", id).param("user", userId)
                .query(String.class)
                .optional()
                .orElseThrow(this::notFound);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Playlist not found");
    }
}
