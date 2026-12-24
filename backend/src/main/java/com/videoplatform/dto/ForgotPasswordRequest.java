package com.videoplatform.dto;

import jakarta.validation.constraints.*;

public record ForgotPasswordRequest(@NotBlank @Size(max = 150) String email,
        String captchaId, String captchaAnswer) {
}
