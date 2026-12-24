package com.videoplatform.dto;

/** contains: the video asked about is in it. thumbnailUrl is the one of its first video. */
public record PlaylistSummary(Long id, String name, long videoCount, boolean contains, String thumbnailUrl) {
}
