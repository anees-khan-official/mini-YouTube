package com.videoplatform.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(@NotBlank String email, @NotBlank String password,
        String captchaId, String captchaAnswer) {
}
