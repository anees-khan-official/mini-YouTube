package com.videoplatform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private String email;

    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role = Role.USER;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    /** The channel description. */
    private String about;

    private String avatarPath;

    private boolean saveHistory = true;

    /** A login token is only valid while it carries this number. */
    private int tokenVersion;

    /** A blocked account cannot log in and its tokens stop working. */
    private boolean blocked;

    private Instant lastLoginAt;

    /** A temporary account of a visitor; it cannot log in, its token is all it has. */
    private boolean guest;

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getAbout() {
        return about;
    }

    public void setAbout(String about) {
        this.about = about;
    }

    public String getAvatarPath() {
        return avatarPath;
    }

    public void setAvatarPath(String avatarPath) {
        this.avatarPath = avatarPath;
    }

    public String getAvatarUrl() {
        return avatarUrl(id, avatarPath);
    }

    /** Null without a photo. The query part changes with every new photo, so it can be cached. */
    public static String avatarUrl(Long userId, String path) {
        if (path == null) {
            return null;
        }
        String file = path.substring(path.lastIndexOf('/') + 1);
        return "/api/users/" + userId + "/avatar?v=" + file.substring(0, 8);
    }

    public boolean isSaveHistory() {
        return saveHistory;
    }

    public void setSaveHistory(boolean saveHistory) {
        this.saveHistory = saveHistory;
    }

    public int getTokenVersion() {
        return tokenVersion;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public boolean isGuest() {
        return guest;
    }

    public void setGuest(boolean guest) {
        this.guest = guest;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public void endSessions() {
        tokenVersion++;
    }
}
