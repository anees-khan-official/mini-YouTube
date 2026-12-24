package com.videoplatform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "upload_sessions")
public class UploadSession {

    @Id
    private UUID id;

    private Long userId;
    private String originalFilename;
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    private Category category;

    private Long totalSize;

    /** Set once the upload has been turned into a video. */
    private Long videoId;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    protected UploadSession() {
    }

    public UploadSession(Long userId, String originalFilename, String title, String description,
            Category category, Long totalSize) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.originalFilename = originalFilename;
        this.title = title;
        this.description = description;
        this.category = category == null ? Category.OTHER : category;
        this.totalSize = totalSize;
    }

    public UUID getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public Long getTotalSize() {
        return totalSize;
    }

    public Long getVideoId() {
        return videoId;
    }

    public void setVideoId(Long videoId) {
        this.videoId = videoId;
    }
}
