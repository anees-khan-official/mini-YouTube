package com.videoplatform.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One editable part of the website, stored as JSON text. */
@Entity
@Table(name = "site_settings")
public class SiteSetting {

    @Id
    private String name;

    @Column(columnDefinition = "text")
    private String content;

    private Instant updatedAt;

    protected SiteSetting() {
    }

    public SiteSetting(String name, String content) {
        this.name = name;
        this.content = content;
        this.updatedAt = Instant.now();
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
        this.updatedAt = Instant.now();
    }
}
