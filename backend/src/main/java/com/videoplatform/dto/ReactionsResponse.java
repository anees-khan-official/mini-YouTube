package com.videoplatform.dto;

/** Likes of a video and subscribers of its channel; the flags are false for guests. */
public record ReactionsResponse(long likes, boolean liked, boolean saved, long subscribers,
        boolean subscribed) {
}
