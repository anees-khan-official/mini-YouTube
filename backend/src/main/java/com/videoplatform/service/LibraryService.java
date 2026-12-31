package com.videoplatform.service;

import com.videoplatform.dto.ChannelResponse;
import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.Position;
import com.videoplatform.dto.ReactionsResponse;
import com.videoplatform.dto.SubscriptionResponse;
import com.videoplatform.dto.VideoResponse;
import com.videoplatform.entity.User;
import com.videoplatform.entity.Video;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What an account keeps: likes, watch later, history, subscriptions and feedback. */
@Service
@Transactional(readOnly = true)
public class LibraryService {

    /** The video lists of an account. Each query gives video_id and the time it was added. */
    public enum Shelf {
        LIKED("select video_id, created_at as added from video_likes where user_id = :user"),
        WATCH_LATER("select video_id, created_at as added from watch_later where user_id = :user"),
        HISTORY("""
                select video_id, max(viewed_at) as added from video_views
                where user_id = :user group by video_id"""),
        SUBSCRIPTIONS("""
                select v.id as video_id, v.created_at as added from videos v
                join subscriptions s on s.channel_id = v.uploaded_by where s.subscriber_id = :user""");

        private final String query;

        Shelf(String query) {
            this.query = query;
        }
    }

    private final JdbcClient jdbc;
    private final Permissions permissions;
    private final VideoService videos;
    private final ChannelService channels;

    private final UserRepository users;

    LibraryService(JdbcClient jdbc, VideoService videos, ChannelService channels, UserRepository users,
            Permissions permissions) {
        this.permissions = permissions;
        this.users = users;
        this.jdbc = jdbc;
        this.videos = videos;
        this.channels = channels;
    }

    /** Only videos that can be played are listed, newest entry first. */
    public PageResponse<VideoResponse> shelf(Shelf shelf, Long userId, int page, int size) {
        int number = Math.max(page, 0);
        int length = Math.clamp(size, 1, 50);
        String from = " from (" + shelf.query + ") x join videos v on v.id = x.video_id"
                + " where v.streaming_status = 'AVAILABLE'";
        long total = jdbc.sql("select count(*)" + from).param("user", userId).query(Long.class).single();
        List<Long> ids = jdbc.sql("select x.video_id" + from
                        + " order by x.added desc, x.video_id desc limit :limit offset :offset")
                .param("user", userId)
                .param("limit", length)
                .param("offset", (long) number * length)
                .query(Long.class)
                .list();
        return new PageResponse<>(videos.listed(ids), number, length, total,
                (int) ((total + length - 1) / length));
    }

    public ReactionsResponse reactions(Long videoId, Long userId) {
        Video video = videos.visible(videoId, userId);
        Long channel = video.getUploadedBy().getId();
        return new ReactionsResponse(
                count("select count(*) from video_likes where video_id = :id", videoId),
                has("select count(*) from video_likes where user_id = :user and video_id = :id", userId, videoId),
                has("select count(*) from watch_later where user_id = :user and video_id = :id", userId, videoId),
                subscribers(channel),
                subscribed(channel, userId),
                count("select count(*) from comments where video_id = :id", videoId));
    }

    @Transactional
    public ReactionsResponse like(Long videoId, Long userId, boolean on) {
        if (on) {
            permissions.require(userId, Permissions.Action.LIKE);
        }
        set("video_likes", videoId, userId, on);
        return reactions(videoId, userId);
    }

    @Transactional
    public ReactionsResponse watchLater(Long videoId, Long userId, boolean on) {
        set("watch_later", videoId, userId, on);
        return reactions(videoId, userId);
    }

    /** Where to go on; 0 while the history is paused. */
    public Position position(Long videoId, Long userId) {
        videos.visible(videoId, userId);
        if (!savesHistory(userId)) {
            return new Position(0);
        }
        return new Position(jdbc.sql("select seconds from watch_positions where user_id = :user and video_id = :id")
                .param("user", userId)
                .param("id", videoId)
                .query(Long.class)
                .optional()
                .orElse(0L));
    }

    /**
     * Keeps the place in a video. The very beginning and the last moments are not kept, so a
     * finished video starts again. Nothing changes while the history is paused.
     */
    @Transactional
    public void savePosition(Long videoId, Long userId, long seconds) {
        Video video = videos.visible(videoId, userId);
        if (!savesHistory(userId)) {
            return;
        }
        Long length = video.getDurationSeconds();
        boolean atEnd = length != null && seconds >= length - Math.max(5, length / 20);
        if (seconds < 5 || atEnd) {
            jdbc.sql("delete from watch_positions where user_id = :user and video_id = :id")
                    .param("user", userId).param("id", videoId).update();
            return;
        }
        jdbc.sql("""
                        insert into watch_positions (user_id, video_id, seconds) values (:user, :id, :seconds)
                        on conflict (user_id, video_id)
                        do update set seconds = excluded.seconds, updated_at = now()""")
                .param("user", userId).param("id", videoId).param("seconds", seconds).update();
    }

    /** The views stay counted; they are only no longer linked to the account. */
    @Transactional
    public void clearHistory(Long userId) {
        jdbc.sql("update video_views set user_id = null where user_id = :user").param("user", userId).update();
        jdbc.sql("delete from watch_positions where user_id = :user").param("user", userId).update();
    }

    public SubscriptionResponse subscription(Long channelId, Long userId) {
        channels.get(channelId);
        return new SubscriptionResponse(subscribers(channelId), subscribed(channelId, userId));
    }

    @Transactional
    public SubscriptionResponse subscribe(Long channelId, Long userId, boolean on) {
        if (on) {
            permissions.require(userId, Permissions.Action.LIKE);
        }
        channels.get(channelId);
        if (channelId.equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot subscribe to your own channel");
        }
        jdbc.sql(on
                        ? "insert into subscriptions (subscriber_id, channel_id) values (:user, :id) on conflict do nothing"
                        : "delete from subscriptions where subscriber_id = :user and channel_id = :id")
                .param("user", userId)
                .param("id", channelId)
                .update();
        return new SubscriptionResponse(subscribers(channelId), on);
    }

    /** The channels an account follows, by name. */
    public List<ChannelResponse> subscriptions(Long userId) {
        return jdbc.sql("""
                        select u.id from subscriptions s join users u on u.id = s.channel_id
                        where s.subscriber_id = :user order by lower(u.name), u.id""")
                .param("user", userId)
                .query(Long.class)
                .list()
                .stream()
                .map(channels::get)
                .toList();
    }

    @Transactional
    public void feedback(Long userId, String message) {
        permissions.require(userId, Permissions.Action.REPORT);
        jdbc.sql("insert into feedback (user_id, message) values (:user, :message)")
                .param("user", userId)
                .param("message", message.strip())
                .update();
    }

    /** table is one of our own two names, never input. */
    private void set(String table, Long videoId, Long userId, boolean on) {
        videos.visible(videoId, userId);
        jdbc.sql(on
                        ? "insert into " + table + " (user_id, video_id) values (:user, :id) on conflict do nothing"
                        : "delete from " + table + " where user_id = :user and video_id = :id")
                .param("user", userId)
                .param("id", videoId)
                .update();
    }

    private boolean savesHistory(Long userId) {
        return users.findById(userId).map(User::isSaveHistory).orElse(false);
    }

    private long subscribers(Long channelId) {
        return count("select count(*) from subscriptions where channel_id = :id", channelId);
    }

    private boolean subscribed(Long channelId, Long userId) {
        return has("select count(*) from subscriptions where subscriber_id = :user and channel_id = :id",
                userId, channelId);
    }

    private long count(String sql, Long id) {
        return jdbc.sql(sql).param("id", id).query(Long.class).single();
    }

    private boolean has(String sql, Long userId, Long id) {
        return userId != null
                && jdbc.sql(sql).param("user", userId).param("id", id).query(Long.class).single() > 0;
    }
}
