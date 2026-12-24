package com.videoplatform.dto;

import jakarta.validation.constraints.*;

/** videoId is added to a new playlist; it is ignored when renaming. */
public record PlaylistRequest(@NotBlank @Size(max = 100) String name, Long videoId) {
}
