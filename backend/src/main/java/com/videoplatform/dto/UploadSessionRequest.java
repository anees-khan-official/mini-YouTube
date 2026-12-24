package com.videoplatform.dto;

import com.videoplatform.entity.Category;
import jakarta.validation.constraints.*;

public record UploadSessionRequest(
        @NotBlank @Size(max = 255) String filename,
        @NotNull @Positive Long totalSize,
        @NotBlank @Size(max = 255) String title,
        @Size(max = 5000) String description,
        Category category) {
}
