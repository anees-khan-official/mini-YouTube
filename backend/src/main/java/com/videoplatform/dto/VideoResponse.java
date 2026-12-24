package com.videoplatform.dto;

import com.videoplatform.entity.Category;
import com.videoplatform.entity.ProcessingStatus;
import com.videoplatform.entity.Role;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import java.time.Instant;

/**
 * Public view of a video. Server file paths are never included. streamUrl (the original file)
 * and hlsUrl (adaptive) are only filled in for a single video, not in lists. thumbnailUrl and
 * hlsUrl stay null until FFmpeg has made them. customThumbnail: the owner chose the picture.
 */
public record VideoResponse(Long id, String title, String description, Category category,
        Long durationSeconds,
        Long fileSize, ProcessingStatus processingStatus, StreamingStatus streamingStatus,
        String processingError, Long uploaderId, String uploaderName, boolean uploaderVerified, String uploaderAvatarUrl,
        long views,
        Instant createdAt, Instant updatedAt, String thumbnailUrl, String streamUrl, String hlsUrl, boolean customThumbnail) {

    public static VideoResponse from(Video v, long views) {
        return new VideoResponse(v.getId(), v.getTitle(), v.getDescription(), v.getCategory(),
                v.getDurationSeconds(),
                v.getFileSize(), v.getProcessingStatus(), v.getStreamingStatus(), v.getProcessingError(),
                v.getUploadedBy().getId(), v.getUploadedBy().getName(),
                v.getUploadedBy().getRole() == Role.ADMIN, v.getUploadedBy().getAvatarUrl(), views,
                v.getCreatedAt(), v.getUpdatedAt(), null, null, null, v.getCustomThumbnailPath() != null);
    }

    public VideoResponse withThumbnailUrl(String url) {
        return withUrls(url, streamUrl, hlsUrl);
    }

    public VideoResponse withStreamUrl(String url) {
        return withUrls(thumbnailUrl, url, hlsUrl);
    }

    public VideoResponse withHlsUrl(String url) {
        return withUrls(thumbnailUrl, streamUrl, url);
    }

    private VideoResponse withUrls(String thumbnail, String stream, String hls) {
        return new VideoResponse(id, title, description, category, durationSeconds, fileSize, processingStatus,
                streamingStatus, processingError, uploaderId, uploaderName, uploaderVerified,
                uploaderAvatarUrl, views, createdAt, updatedAt,
                thumbnail, stream, hls, customThumbnail);
    }
}
