package com.videoplatform.dto;

import java.time.Instant;

/** Public view of an account. The email address is never included. */
public record ChannelResponse(Long id, String name, String about, String avatarUrl, long videoCount,
        Instant joinedAt) {
}
