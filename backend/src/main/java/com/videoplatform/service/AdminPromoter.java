package com.videoplatform.service;

import com.videoplatform.entity.Role;
import com.videoplatform.entity.User;
import com.videoplatform.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes admins when the backend starts. The accounts listed in ADMIN_EMAILS are made admins if they
 * already exist: register first, so nobody else can take the address and the role. The account of
 * ADMIN_EMAIL and ADMIN_PASSWORD is created when it is missing (and made admin), so the owner can
 * log in with the normal login form. An existing account keeps its own password.
 */
@Component
public class AdminPromoter {

    private static final Logger log = LoggerFactory.getLogger(AdminPromoter.class);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String emails;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;

    AdminPromoter(UserRepository users, PasswordEncoder passwords, @Value("${app.admin-emails}") String emails,
            @Value("${app.admin-email:}") String adminEmail, @Value("${app.admin-password:}") String adminPassword,
            @Value("${app.admin-name:Admin}") String adminName) {
        this.users = users;
        this.passwords = passwords;
        this.emails = emails;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void promote() {
        createOwner();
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

    /** The owner account of ADMIN_EMAIL and ADMIN_PASSWORD; the password is only used for a new account. */
    private void createOwner() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            return;
        }
        String email = adminEmail.strip().toLowerCase(Locale.ROOT);
        if (adminPassword.length() < 8 || adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            log.warn("ADMIN_PASSWORD must be 8 to 72 bytes long: the admin account was not created");
            return;
        }
        users.findByEmailIgnoreCase(email).ifPresentOrElse(user -> {
            if (user.getRole() != Role.ADMIN) {
                user.setRole(Role.ADMIN);
                log.info("Account {} is now an admin (ADMIN_EMAIL)", user.getId());
            }
        }, () -> {
            User admin = new User();
            admin.setName(adminName.strip());
            admin.setEmail(email);
            admin.setPasswordHash(passwords.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            log.info("Admin account {} was created (ADMIN_EMAIL)", users.save(admin).getId());
        });
    }
}
