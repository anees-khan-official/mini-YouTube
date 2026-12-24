package com.videoplatform.dto;

import jakarta.validation.constraints.NotBlank;

/** Asked again before something that cannot be undone. */
public record ConfirmRequest(@NotBlank String password) {
}
