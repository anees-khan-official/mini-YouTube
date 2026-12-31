package com.videoplatform.service;

import com.videoplatform.dto.SiteContent;
import com.videoplatform.entity.Role;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.SiteSettingRepository;
import com.videoplatform.repository.UserRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * What each role may do (Roles & Permissions). An admin switches every cell of the table on or off. Visitors
 * without an account are "guest"; the others are "user" or "admin". Not switched means the built-in default.
 */
@Component
public class Permissions {

    private static final Logger log = LoggerFactory.getLogger(Permissions.class);
    private static final long KEEP_MILLIS = 2000;

    /** What can be allowed. The first ones are for using the website, the last four are admin powers. */
    public enum Action {
        WATCH("Watching is switched off by an admin", false),
        LIKE("Likes and subscriptions are switched off by an admin", false),
        COMMENT("Comments are switched off by an admin", false),
        PLAYLIST("Playlists are switched off by an admin", false),
        UPLOAD("Uploading is switched off by an admin", false),
        REPORT("Reports and feedback are switched off by an admin", false),
        MODERATE("You are not allowed to edit or delete other people's content", true),
        USERS("You are not allowed to manage users", true),
        SITE("You are not allowed to change the website", true),
        VIEW("You are not allowed to see this", true);

        private final String message;
        private final boolean power;

        Action(String message, boolean power) {
            this.message = message;
            this.power = power;
        }

        public boolean isPower() {
            return power;
        }
    }

    public enum Who {
        GUEST, USER, ADMIN
    }

    private record Saved(Map<String, Boolean> map, long at) {
    }

    private final SiteSettingRepository settings;
    private final UserRepository users;
    private final JsonMapper json;
    private volatile Saved saved;

    Permissions(SiteSettingRepository settings, UserRepository users, JsonMapper json) {
        this.settings = settings;
        this.users = users;
        this.json = json;
    }

    /** The names of the keys in the saved table, like "COMMENT.USER". */
    public static boolean validKey(String key) {
        String[] parts = key == null ? new String[0] : key.split("\\.");
        return parts.length == 2 && Arrays.stream(Action.values()).anyMatch(a -> a.name().equals(parts[0]))
                && Arrays.stream(Who.values()).anyMatch(w -> w.name().equals(parts[1]));
    }

    /** Whether the role may do it: what the admin saved, or else the built-in rule. */
    public boolean allowed(Action action, Who who) {
        Boolean value = table().get(action.name() + "." + who.name());
        return value != null ? value : defaultOn(action, who);
    }

    static boolean defaultOn(Action action, Who who) {
        return switch (action) {
            case WATCH -> true;
            case LIKE, COMMENT, PLAYLIST, UPLOAD, REPORT -> who != Who.GUEST;
            default -> who == Who.ADMIN;
        };
    }

    public Who whoIs(Long userId) {
        if (userId == null) {
            return Who.GUEST;
        }
        return users.findById(userId)
                .map(user -> user.isGuest() ? Who.GUEST : user.getRole() == Role.ADMIN ? Who.ADMIN : Who.USER)
                .orElse(Who.GUEST);
    }

    public boolean can(Long userId, Action action) {
        return allowed(action, whoIs(userId));
    }

    public void require(Long userId, Action action) {
        if (!can(userId, action)) {
            throw new ApiException(HttpStatus.FORBIDDEN, action.message);
        }
    }

    /** The admin powers this account has, for the pages of the admin panel. */
    public List<Action> powers(Long userId) {
        Who who = whoIs(userId);
        return Arrays.stream(Action.values()).filter(Action::isPower).filter(action -> allowed(action, who)).toList();
    }

    /** Whether guests may do anything but watch: then every visitor gets a guest account when the page opens. */
    public boolean guestsMayAct() {
        return Arrays.stream(Action.values()).filter(action -> action != Action.WATCH)
                .anyMatch(action -> allowed(action, Who.GUEST));
    }

    /** Whether visitors without an account may watch. */
    public boolean guestsMayWatch() {
        return allowed(Action.WATCH, Who.GUEST);
    }

    /** What this caller may do, by action: for the website to show or hide its buttons (nothing is decided there). */
    public Map<String, Boolean> forCaller(Long userId) {
        Who who = whoIs(userId);
        Map<String, Boolean> can = new java.util.LinkedHashMap<>();
        for (Action action : Action.values()) {
            can.put(action.name(), allowed(action, who));
        }
        return can;
    }

    /** Every cell of the Roles & Permissions table with the value that counts, like "COMMENT.USER". */
    public Map<String, Boolean> effective() {
        Map<String, Boolean> cells = new java.util.LinkedHashMap<>();
        for (Action action : Action.values()) {
            for (Who who : Who.values()) {
                cells.put(action.name() + "." + who.name(), allowed(action, who));
            }
        }
        return cells;
    }

    /** Called when an admin saved the table, so the change counts at once. */
    public void refresh() {
        saved = null;
    }

    private Map<String, Boolean> table() {
        Saved now = saved;
        if (now != null && System.currentTimeMillis() - now.at() < KEEP_MILLIS) {
            return now.map();
        }
        Map<String, Boolean> map = settings.findById("site").map(setting -> {
            try {
                SiteContent content = json.readValue(setting.getContent(), SiteContent.class);
                return content.settings() == null || content.settings().permissions() == null
                        ? Map.<String, Boolean>of() : content.settings().permissions();
            } catch (JacksonException e) {
                log.warn("The saved permissions could not be read: {}", e.getMessage());
                return Map.<String, Boolean>of();
            }
        }).orElse(Map.of());
        saved = new Saved(map, System.currentTimeMillis());
        return map;
    }
}
