package com.videoplatform.dto;

import jakarta.validation.constraints.*;

public record WatchedRequest(@PositiveOrZero long seconds, @NotBlank String key) {
}
