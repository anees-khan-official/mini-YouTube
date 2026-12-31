package com.videoplatform.service;

import com.videoplatform.dto.CommentPage;
import com.videoplatform.dto.CommentRequest;
import com.videoplatform.dto.CommentResponse;
import com.videoplatform.entity.Role;
import com.videoplatform.entity.User;
import com.videoplatform.entity.Video;
import com.videoplatform.exception.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Comments on a video, with one level of replies. */
@Service
@Transactional(readOnly = true)
public class CommentService {

    private static final int PAGE_SIZE = 20;
    private static final String SELECT = """
            select c.id, c.parent_id, c.body, c.created_at, u.id as author_id, u.name, u.avatar_path, u.role,
                   (select count(*) from comments r where r.parent_id = c.id) as replies
            from comments c join users u on u.id = c.user_id
            """;

    private final JdbcClient jdbc;
    private final Permissions permissions;
    private final VideoService videos;
    private final Admins admins;

    CommentService(JdbcClient jdbc, VideoService videos, Admins admins, Permissions permissions) {
        this.permissions = permissions;
        this.jdbc = jdbc;
        this.videos = videos;
        this.admins = admins;
    }

    private record Place(Long videoId, Long parentId, Long authorId) {
    }

    /** Newest first. */
    public CommentPage comments(Long videoId, Long userId, int page) {
        Video video = videos.visible(videoId, userId);
        return page(video, userId, page, "c.video_id = :id and c.parent_id is null", videoId, "c.id desc");
    }

    /** Oldest first, so a conversation reads downwards. */
    public CommentPage replies(Long commentId, Long userId, int page) {
        Video video = videos.visible(place(commentId).videoId(), userId);
        return page(video, userId, page, "c.parent_id = :id", commentId, "c.id");
    }

    @Transactional
    public CommentResponse add(Long videoId, CommentRequest request, Long userId) {
        permissions.require(userId, Permissions.Action.COMMENT);
        Video video = videos.visible(videoId, userId);
        Long parent = null;
        if (request.parentId() != null) {
            Place answered = place(request.parentId());
            if (!answered.videoId().equals(videoId)) {
                throw notFound();
            }
            // a reply to a reply joins the same conversation
            parent = answered.parentId() != null ? answered.parentId() : request.parentId();
        }
        Long id = jdbc.sql("""
                        insert into comments (video_id, user_id, parent_id, body)
                        values (:video, :user, :parent, :body) returning id""")
                .param("video", videoId)
                .param("user", userId)
                .param("parent", parent, java.sql.Types.BIGINT)
                .param("body", request.text().strip())
                .query(Long.class)
                .single();
        boolean admin = admins.can(userId, Permissions.Action.MODERATE);
        return jdbc.sql(SELECT + " where c.id = :id")
                .param("id", id)
                .query((row, n) -> response(row, video, userId, admin))
                .single();
    }

    /** By its author, the owner of the video, or an admin. Replies go with it. */
    @Transactional
    public void delete(Long commentId, Long userId) {
        Place comment = place(commentId);
        boolean allowed = comment.authorId().equals(userId)
                || videos.visible(comment.videoId(), userId).getUploadedBy().getId().equals(userId)
                || admins.can(userId, Permissions.Action.MODERATE);
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only delete your own comments");
        }
        jdbc.sql("delete from comments where id = :id").param("id", commentId).update();
    }

    private CommentPage page(Video video, Long userId, int page, String where, Long id, String order) {
        int number = Math.max(page, 0);
        long matching = jdbc.sql("select count(*) from comments c where " + where)
                .param("id", id).query(Long.class).single();
        boolean admin = admins.can(userId, Permissions.Action.MODERATE);
        List<CommentResponse> items = jdbc.sql(SELECT + " where " + where + " order by " + order
                        + " limit :limit offset :offset")
                .param("id", id)
                .param("limit", PAGE_SIZE)
                .param("offset", (long) number * PAGE_SIZE)
                .query((row, n) -> response(row, video, userId, admin))
                .list();
        long all = jdbc.sql("select count(*) from comments where video_id = :id")
                .param("id", video.getId()).query(Long.class).single();
        return new CommentPage(items, number, (int) ((matching + PAGE_SIZE - 1) / PAGE_SIZE), all);
    }

    private static CommentResponse response(ResultSet row, Video video, Long viewer, boolean admin)
            throws SQLException {
        Long author = row.getLong("author_id");
        Long owner = video.getUploadedBy().getId();
        Long parent = row.getObject("parent_id", Long.class);
        return new CommentResponse(row.getLong("id"), parent, row.getString("body"),
                row.getObject("created_at", OffsetDateTime.class).toInstant(), author, row.getString("name"),
                User.avatarUrl(author, row.getString("avatar_path")),
                Role.ADMIN.name().equals(row.getString("role")), author.equals(owner), row.getLong("replies"),
                viewer != null && (viewer.equals(author) || viewer.equals(owner) || admin));
    }

    private Place place(Long commentId) {
        return jdbc.sql("select video_id, parent_id, user_id from comments where id = :id")
                .param("id", commentId)
                .query((row, n) -> new Place(row.getLong("video_id"), row.getObject("parent_id", Long.class),
                        row.getLong("user_id")))
                .optional()
                .orElseThrow(this::notFound);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Comment not found");
    }
}
