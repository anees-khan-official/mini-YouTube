package com.videoplatform.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** What an admin did, for the Activity Logs page. */
@Service
public class ActivityLog {

    private final JdbcClient jdbc;

    ActivityLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Joins the transaction of the change it describes. */
    public void record(Long adminId, String action, String detail) {
        String text = detail == null ? null : detail.length() > 500 ? detail.substring(0, 500) : detail;
        jdbc.sql("insert into activity_logs (admin_id, admin_name, action, detail) "
                        + "select id, name, :action, :detail from users where id = :admin")
                .param("admin", adminId)
                .param("action", action)
                .param("detail", text, java.sql.Types.VARCHAR)
                .update();
    }
}
