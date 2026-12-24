package com.videoplatform.service;

import com.videoplatform.entity.Role;
import com.videoplatform.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes the accounts listed in ADMIN_EMAILS admins when the backend starts. Only accounts that
 * already exist are changed: register first, so nobody else can take the address and the role.
 */
@Component
public class AdminPromoter {

    private static final Logger log = LoggerFactory.getLogger(AdminPromoter.class);

    private final UserRepository users;
    private final String emails;

    AdminPromoter(UserRepository users, @Value("${app.admin-emails}") String emails) {
        this.users = users;
        this.emails = emails;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void promote() {
        for (String email : emails.split(",")) {
            if (email.isBlank()) {
                continue;
            }
            users.findByEmailIgnoreCase(email.strip()).ifPresentOrElse(user -> {
                if (user.getRole() != Role.ADMIN) {
                    user.setRole(Role.ADMIN);
                    log.info("Account {} is now an admin (ADMIN_EMAILS)", user.getId());
                }
            }, () -> log.warn("ADMIN_EMAILS has an address without an account: register it, then restart"));
        }
    }
}
