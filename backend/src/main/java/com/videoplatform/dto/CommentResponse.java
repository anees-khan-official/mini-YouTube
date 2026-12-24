package com.videoplatform.dto;

import java.time.Instant;

/** creator: written by the owner of the video. canDelete: the caller may remove it. */
public record CommentResponse(Long id, Long parentId, String text, Instant createdAt, Long authorId,
        String authorName, String authorAvatarUrl, boolean authorVerified, boolean creator, long replies,
        boolean canDelete) {
}
