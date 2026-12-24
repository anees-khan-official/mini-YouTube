package com.videoplatform.dto;

import java.util.List;

/** One page of comments or replies; totalComments counts every comment and reply of the video. */
public record CommentPage(List<CommentResponse> items, int page, int totalPages, long totalComments) {
}
