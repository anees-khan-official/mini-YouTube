package com.videoplatform.dto;

import com.videoplatform.entity.Category;
import jakarta.validation.constraints.*;

/** A missing category leaves it unchanged. */
public record VideoUpdateRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 5000) String description,
        Category category) {
}
