package com.videoplatform.service;

import com.videoplatform.dto.AdminRequests.NewAnnouncement;
import com.videoplatform.exception.ApiException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Announcements (a banner on top of the website) and notifications (messages in everyone's bell). */
@Service
@Transactional
public class AnnouncementService {

    private final JdbcClient jdbc;
    private final Admins admins;
    private final ActivityLog activity;

    AnnouncementService(JdbcClient jdbc, Admins admins, ActivityLog activity) {
        this.jdbc = jdbc;
        this.admins = admins;
        this.activity = activity;
    }

    /** What every visitor sees: the active ones, newest first. */
    @Transactional(readOnly = true)
    public Map<String, Object> active() {
        return Map.of("announcements", rows("ANNOUNCEMENT", true, 3), "notifications", rows("NOTIFICATION", true, 20));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> all(Long adminId, String kind) {
        admins.require(adminId, Permissions.Action.SITE);
        return rows(kind, false, 100);
    }

    public void create(Long adminId, NewAnnouncement request) {
        admins.require(adminId, Permissions.Action.SITE);
        jdbc.sql("insert into announcements (kind, title, message) values (:kind, :title, :message)")
                .param("kind", request.kind()).param("title", request.title().strip())
                .param("message", request.message().strip()).update();
        activity.record(adminId, "ANNOUNCEMENT".equals(request.kind()) ? "Posted an announcement" : "Sent a notification",
                request.title().strip());
    }

    public void setActive(Long adminId, Long id, boolean active) {
        admins.require(adminId, Permissions.Action.SITE);
        if (jdbc.sql("update announcements set active = :active where id = :id").param("active", active)
                .param("id", id).update() == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Not found");
        }
        activity.record(adminId, active ? "Showed an announcement" : "Hid an announcement", "Item " + id);
    }

    public void delete(Long adminId, Long id) {
        admins.require(adminId, Permissions.Action.SITE);
        jdbc.sql("delete from announcements where id = :id").param("id", id).update();
        activity.record(adminId, "Deleted an announcement", "Item " + id);
    }

    private List<Map<String, Object>> rows(String kind, boolean onlyActive, int limit) {
        return jdbc.sql("select id, kind, title, message, active, created_at as \"createdAt\" from announcements"
                        + " where kind = :kind" + (onlyActive ? " and active" : "") + " order by id desc limit :limit")
                .param("kind", kind).param("limit", limit).query().listOfRows();
    }
}
