package com.videoplatform.dto;

public record PlaylistResponse(Long id, String name, PageResponse<VideoResponse> videos) {
}
