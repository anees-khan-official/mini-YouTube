package com.videoplatform.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Guest accounts nobody used for a month, and that left nothing behind, are removed. */
@Component
public class GuestCleanup {

    private static final Logger log = LoggerFactory.getLogger(GuestCleanup.class);

    private final JdbcClient jdbc;

    GuestCleanup(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT12H")
    @Transactional
    public void removeUnusedGuests() {
        int removed = jdbc.sql("""
                delete from users u where u.guest and u.created_at < now() - interval '30 days'
                  and not exists (select 1 from videos v where v.uploaded_by = u.id)
                  and not exists (select 1 from comments c where c.user_id = u.id)
                  and not exists (select 1 from playlists p where p.user_id = u.id)""").update();
        if (removed > 0) {
            log.info("Removed {} unused guest accounts", removed);
        }
    }
}
