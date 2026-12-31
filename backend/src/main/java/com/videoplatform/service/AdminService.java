package com.videoplatform.service;

import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.VideoUpdateRequest;
import com.videoplatform.entity.Role;
import com.videoplatform.entity.User;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What the admin panel shows and changes: counts, lists of everything and the actions on users,
 * videos, comments, playlists and tickets. Every method checks the role again, and every change
 * goes into the activity log.
 */
@Service
@Transactional
public class AdminService {

    private static final int PAGE_SIZE = 20;
    /** A tab of the Support pages: tickets are the "Contact Support" and "Report a Problem" messages. */
    private static final String TICKET = "(f.message like '[Support]%' or f.message like '[Problem]%')";
    private static final String ACTIVE = "(not u.guest and not u.blocked and (u.last_login_at > now() - interval '30 days'"
            + " or u.created_at > now() - interval '30 days'))";

    private final JdbcClient jdbc;
    private final Admins admins;
    private final ActivityLog activity;
    private final UserRepository users;
    private final VideoService videos;
    private final CommentService comments;
    private final AccountService accounts;

    AdminService(JdbcClient jdbc, Admins admins, ActivityLog activity, UserRepository users, VideoService videos,
            CommentService comments, AccountService accounts) {
        this.jdbc = jdbc;
        this.admins = admins;
        this.activity = activity;
        this.users = users;
        this.videos = videos;
        this.comments = comments;
        this.accounts = accounts;
    }

    // ---- overview and analytics

    @Transactional(readOnly = true)
    public Map<String, Object> stats(Long adminId) {
        admins.require(adminId, Permissions.Action.VIEW);
        return jdbc.sql("select"
                + " (select count(*) from users where not guest) as \"users\","
                + " (select count(*) from users u where " + ACTIVE + ") as \"activeUsers\","
                + " (select count(*) from users where blocked and not guest) as \"blockedUsers\","
                + " (select count(*) from users where not guest and created_at > now() - interval '1 day') as \"usersToday\","
                + " (select count(*) from videos) as \"videos\","
                + " (select count(*) from videos where created_at > now() - interval '1 day') as \"videosToday\","
                + " (select count(*) from comments) as \"comments\","
                + " (select count(*) from playlists) as \"playlists\","
                + " (select count(*) from video_views) as \"views\","
                + " (select count(*) from video_views where viewed_at > now() - interval '1 day') as \"viewsToday\","
                + " (select count(distinct video_id) from reports where resolved_at is null) as \"openReports\","
                + " (select count(*) from feedback f where status = 'OPEN' and " + TICKET + ") as \"openTickets\","
                + " (select count(*) from feedback f where status = 'OPEN' and not " + TICKET + ") as \"openMessages\"")
                .query().singleRow();
    }

    /** Views, new videos and new accounts for each of the last days. */
    @Transactional(readOnly = true)
    public Map<String, Object> series(Long adminId, int days) {
        admins.require(adminId, Permissions.Action.VIEW);
        int range = Math.min(Math.max(days, 1), 365);
        return Map.of(
                "views", perDay("video_views", "viewed_at", range, ""),
                "uploads", perDay("videos", "created_at", range, ""),
                "signups", perDay("users", "created_at", range, " and not t.guest"));
    }

    private List<Map<String, Object>> perDay(String table, String column, int days, String extra) {
        // the table and column are fixed names above, never user input
        return jdbc.sql("select to_char(d, 'YYYY-MM-DD') as \"day\", count(t.id) as \"count\""
                        + " from generate_series(current_date - (cast(:days as int) - 1) * interval '1 day', current_date,"
                        + " interval '1 day') d left join " + table + " t on t." + column + "::date = d::date" + extra
                        + " group by d order by d")
                .param("days", days)
                .query().listOfRows();
    }

    /** Videos by their views in the last days; also the "trending" list when the range is short. */
    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> videoViews(Long adminId, int days, String query, int page, int size) {
        admins.require(adminId, Permissions.Action.VIEW);
        int number = Math.max(page, 0);
        int limit = Math.min(Math.max(size, 1), 50);
        String like = LikePattern.contains(query == null ? "" : query);
        long total = jdbc.sql("select count(*) from videos where lower(title) like :like escape '\\'")
                .param("like", like).query(Long.class).single();
        List<Map<String, Object>> items = jdbc.sql("""
                        select v.id, v.title, v.category, u.name as "uploaderName",
                               count(vv.id) filter (where vv.viewed_at > now() - cast(:days as int) * interval '1 day') as "rangeViews",
                               count(vv.id) as "totalViews"
                        from videos v join users u on u.id = v.uploaded_by
                             left join video_views vv on vv.video_id = v.id
                        where lower(v.title) like :like escape '\\'
                        group by v.id, u.name
                        order by "rangeViews" desc, "totalViews" desc, v.id desc
                        limit :limit offset :offset""")
                .param("days", Math.min(Math.max(days, 1), 365))
                .param("like", like).param("limit", limit).param("offset", (long) number * limit)
                .query().listOfRows();
        return page(items, number, limit, total);
    }

    /** Reports by reason, and the most reported videos that are still open. */
    @Transactional(readOnly = true)
    public Map<String, Object> reportStats(Long adminId) {
        admins.require(adminId, Permissions.Action.VIEW);
        return Map.of(
                "byReason", jdbc.sql("""
                        select reason as "reason", count(*) as "total",
                               count(*) filter (where resolved_at is null) as "open"
                        from reports group by reason order by count(*) desc""").query().listOfRows(),
                "topVideos", jdbc.sql("""
                        select v.id, v.title, count(*) as "reports"
                        from reports r join videos v on v.id = r.video_id
                        where r.resolved_at is null group by v.id, v.title
                        order by count(*) desc, v.id limit 10""").query().listOfRows(),
                "totals", jdbc.sql("""
                        select count(*) as "all", count(*) filter (where resolved_at is null) as "open",
                               count(*) filter (where resolved_at is not null) as "dismissed"
                        from reports""").query().singleRow());
    }

    // ---- videos, comments, playlists

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> videos(Long adminId, String query, String category, int page) {
        admins.require(adminId, Permissions.Action.MODERATE);
        int number = Math.max(page, 0);
        String like = LikePattern.contains(query == null ? "" : query);
        String cat = category == null ? "" : category;
        long total = jdbc.sql("""
                        select count(*) from videos v join users u on u.id = v.uploaded_by
                        where (lower(v.title) like :like escape '\\' or lower(u.name) like :like escape '\\')
                          and (:category = '' or v.category = :category)""")
                .param("like", like).param("category", cat).query(Long.class).single();
        List<Map<String, Object>> items = jdbc.sql("""
                        select v.id, v.title, v.description, v.category, v.processing_status as "status",
                               v.duration_seconds as "durationSeconds", v.created_at as "createdAt",
                               u.id as "uploaderId", u.name as "uploaderName",
                               (select count(*) from video_views vv where vv.video_id = v.id) as "views"
                        from videos v join users u on u.id = v.uploaded_by
                        where (lower(v.title) like :like escape '\\' or lower(u.name) like :like escape '\\')
                          and (:category = '' or v.category = :category)
                        order by v.created_at desc, v.id desc limit :limit offset :offset""")
                .param("like", like).param("category", cat)
                .param("limit", PAGE_SIZE).param("offset", (long) number * PAGE_SIZE)
                .query().listOfRows();
        return page(items, number, PAGE_SIZE, total);
    }

    public void updateVideo(Long adminId, Long videoId, VideoUpdateRequest request) {
        admins.require(adminId, Permissions.Action.MODERATE);
        videos.update(videoId, request, adminId);
        activity.record(adminId, "Edited a video", "Video " + videoId + ": " + request.title().trim());
    }

    public void deleteVideo(Long adminId, Long videoId) {
        admins.require(adminId, Permissions.Action.MODERATE);
        String title = jdbc.sql("select title from videos where id = :id").param("id", videoId)
                .query(String.class).optional().orElse("");
        videos.delete(videoId, adminId);
        activity.record(adminId, "Deleted a video", "Video " + videoId + ": " + title);
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> comments(Long adminId, String query, int page) {
        admins.require(adminId, Permissions.Action.MODERATE);
        int number = Math.max(page, 0);
        String like = LikePattern.contains(query == null ? "" : query);
        long total = jdbc.sql("""
                        select count(*) from comments c join users u on u.id = c.user_id
                        where lower(c.body) like :like escape '\\' or lower(u.name) like :like escape '\\'""")
                .param("like", like).query(Long.class).single();
        List<Map<String, Object>> items = jdbc.sql("""
                        select c.id, c.body, c.created_at as "createdAt", c.parent_id as "parentId",
                               u.id as "userId", u.name as "userName", v.id as "videoId", v.title as "videoTitle"
                        from comments c join users u on u.id = c.user_id join videos v on v.id = c.video_id
                        where lower(c.body) like :like escape '\\' or lower(u.name) like :like escape '\\'
                        order by c.id desc limit :limit offset :offset""")
                .param("like", like).param("limit", PAGE_SIZE).param("offset", (long) number * PAGE_SIZE)
                .query().listOfRows();
        return page(items, number, PAGE_SIZE, total);
    }

    public void deleteComment(Long adminId, Long commentId) {
        admins.require(adminId, Permissions.Action.MODERATE);
        String body = jdbc.sql("select body from comments where id = :id").param("id", commentId)
                .query(String.class).optional().orElse("");
        comments.delete(commentId, adminId);
        activity.record(adminId, "Deleted a comment", "Comment " + commentId + ": " + body);
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> playlists(Long adminId, String query, int page) {
        admins.require(adminId, Permissions.Action.MODERATE);
        int number = Math.max(page, 0);
        String like = LikePattern.contains(query == null ? "" : query);
        long total = jdbc.sql("""
                        select count(*) from playlists p join users u on u.id = p.user_id
                        where lower(p.name) like :like escape '\\' or lower(u.name) like :like escape '\\'""")
                .param("like", like).query(Long.class).single();
        List<Map<String, Object>> items = jdbc.sql("""
                        select p.id, p.name, p.created_at as "createdAt", u.id as "ownerId", u.name as "ownerName",
                               (select count(*) from playlist_videos pv where pv.playlist_id = p.id) as "videos"
                        from playlists p join users u on u.id = p.user_id
                        where lower(p.name) like :like escape '\\' or lower(u.name) like :like escape '\\'
                        order by p.id desc limit :limit offset :offset""")
                .param("like", like).param("limit", PAGE_SIZE).param("offset", (long) number * PAGE_SIZE)
                .query().listOfRows();
        return page(items, number, PAGE_SIZE, total);
    }

    public void deletePlaylist(Long adminId, Long playlistId) {
        admins.require(adminId, Permissions.Action.MODERATE);
        String name = jdbc.sql("select name from playlists where id = :id").param("id", playlistId)
                .query(String.class).optional().orElse(null);
        if (name == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Playlist not found");
        }
        jdbc.sql("delete from playlists where id = :id").param("id", playlistId).update();
        activity.record(adminId, "Deleted a playlist", "Playlist " + playlistId + ": " + name);
    }

    /** How many videos each category holds, for Category Management. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> categoryCounts(Long adminId) {
        admins.require(adminId, Permissions.Action.SITE);
        return jdbc.sql("select category as \"value\", count(*) as \"videos\" from videos group by category")
                .query().listOfRows();
    }

    // ---- users

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> users(Long adminId, String filter, String query, int page) {
        admins.require(adminId, Permissions.Action.USERS);
        int number = Math.max(page, 0);
        String like = LikePattern.contains(query == null ? "" : query);
        String where = switch (filter == null ? "all" : filter) {
            case "active" -> ACTIVE;
            case "blocked" -> "u.blocked";
            case "admins" -> "u.role = 'ADMIN'";
            default -> "true";
        };
        String match = "(lower(u.name) like :like escape '\\' or lower(u.email) like :like escape '\\') and not u.guest and " + where;
        long total = jdbc.sql("select count(*) from users u where " + match)
                .param("like", like).query(Long.class).single();
        List<Map<String, Object>> items = jdbc.sql("select u.id, u.name, u.email, u.role, u.blocked,"
                        + " u.created_at as \"createdAt\", u.last_login_at as \"lastLoginAt\","
                        + " (select count(*) from videos v where v.uploaded_by = u.id) as \"videos\""
                        + " from users u where " + match + " order by u.id desc limit :limit offset :offset")
                .param("like", like).param("limit", PAGE_SIZE).param("offset", (long) number * PAGE_SIZE)
                .query().listOfRows();
        return page(items, number, PAGE_SIZE, total);
    }

    public void setBlocked(Long adminId, Long userId, boolean blocked) {
        admins.require(adminId, Permissions.Action.USERS);
        User user = other(adminId, userId);
        if (blocked && user.getRole() == Role.ADMIN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Remove the admin rights first");
        }
        user.setBlocked(blocked);
        if (blocked) {
            user.endSessions();
        }
        activity.record(adminId, blocked ? "Blocked a user" : "Unblocked a user", user.getName() + " (" + user.getEmail() + ")");
    }

    public void setRole(Long adminId, Long userId, Role role) {
        admins.require(adminId);
        User user = other(adminId, userId);
        if (role == Role.ADMIN && user.isBlocked()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unblock the account first");
        }
        user.setRole(role);
        activity.record(adminId, role == Role.ADMIN ? "Made a user an admin" : "Removed admin rights",
                user.getName() + " (" + user.getEmail() + ")");
    }

    public void deleteUser(Long adminId, Long userId) {
        admins.require(adminId, Permissions.Action.USERS);
        User user = other(adminId, userId);
        if (user.getRole() == Role.ADMIN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Remove the admin rights first");
        }
        String who = user.getName() + " (" + user.getEmail() + ")";
        accounts.deleteByAdmin(userId);
        activity.record(adminId, "Deleted a user", who);
    }

    /** Admins act on other accounts, never on their own. */
    private User other(Long adminId, Long userId) {
        if (adminId.equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot do this to your own account");
        }
        return users.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    // ---- tickets and messages

    /** kind "tickets": Contact Support and Report a Problem; "messages": everything else sent as feedback. */
    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> feedback(Long adminId, String kind, String status, int page) {
        admins.require(adminId, Permissions.Action.VIEW);
        int number = Math.max(page, 0);
        String where = ("tickets".equals(kind) ? TICKET : "not " + TICKET)
                + (status == null || status.isBlank() ? "" : " and f.status = :status");
        var count = jdbc.sql("select count(*) from feedback f where " + where);
        var rows = jdbc.sql("select f.id, f.message, f.status, f.created_at as \"createdAt\", u.id as \"userId\","
                + " u.name as \"userName\", u.email as \"userEmail\" from feedback f join users u on u.id = f.user_id"
                + " where " + where + " order by (f.status = 'OPEN') desc, f.id desc limit :limit offset :offset");
        if (status != null && !status.isBlank()) {
            count = count.param("status", status);
            rows = rows.param("status", status);
        }
        long total = count.query(Long.class).single();
        List<Map<String, Object>> items = rows.param("limit", PAGE_SIZE).param("offset", (long) number * PAGE_SIZE)
                .query().listOfRows();
        return page(items, number, PAGE_SIZE, total);
    }

    public void setFeedbackStatus(Long adminId, Long id, String status) {
        admins.require(adminId, Permissions.Action.VIEW);
        if (!"OPEN".equals(status) && !"DONE".equals(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The status must be OPEN or DONE");
        }
        if (jdbc.sql("update feedback set status = :status where id = :id").param("status", status)
                .param("id", id).update() == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Message not found");
        }
        activity.record(adminId, "DONE".equals(status) ? "Marked a message done" : "Reopened a message", "Message " + id);
    }

    public void deleteFeedback(Long adminId, Long id) {
        admins.require(adminId, Permissions.Action.VIEW);
        jdbc.sql("delete from feedback where id = :id").param("id", id).update();
        activity.record(adminId, "Deleted a message", "Message " + id);
    }

    // ---- activity log

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> logs(Long adminId, int page) {
        admins.require(adminId, Permissions.Action.VIEW);
        int number = Math.max(page, 0);
        long total = jdbc.sql("select count(*) from activity_logs").query(Long.class).single();
        List<Map<String, Object>> items = jdbc.sql("""
                        select id, admin_name as "adminName", action as "action", detail as "detail",
                               created_at as "createdAt" from activity_logs
                        order by id desc limit :limit offset :offset""")
                .param("limit", PAGE_SIZE).param("offset", (long) number * PAGE_SIZE)
                .query().listOfRows();
        return page(items, number, PAGE_SIZE, total);
    }

    private static <T> PageResponse<T> page(List<T> items, int page, int size, long total) {
        return new PageResponse<>(items, page, size, total, (int) ((total + size - 1) / size));
    }
}
