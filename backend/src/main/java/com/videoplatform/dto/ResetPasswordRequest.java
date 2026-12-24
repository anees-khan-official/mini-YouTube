package com.videoplatform.dto;

import jakarta.validation.constraints.*;

public record ResetPasswordRequest(
        @NotBlank @Size(max = 150) String email,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "must be the 6 digit code") String code,
        @NotBlank @Size(min = 8, max = 72) String newPassword) {
}
