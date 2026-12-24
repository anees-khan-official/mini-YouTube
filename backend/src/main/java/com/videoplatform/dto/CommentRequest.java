package com.videoplatform.dto;

import jakarta.validation.constraints.*;

/** parentId is the comment being answered, or null for a new comment. */
public record CommentRequest(@NotBlank @Size(max = 1000) String text, Long parentId) {
}
