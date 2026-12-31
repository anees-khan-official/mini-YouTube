package com.videoplatform.dto;

import com.videoplatform.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The bodies of the admin panel's changes. */
public final class AdminRequests {

    private AdminRequests() {
    }

    public record Blocked(boolean blocked) {
    }

    public record RoleChange(@NotNull Role role) {
    }

    public record Status(@NotBlank String status) {
    }

    public record Active(boolean active) {
    }

    /** kind is ANNOUNCEMENT (a banner) or NOTIFICATION (a message in the bell). */
    public record NewAnnouncement(
            @NotBlank @Pattern(regexp = "ANNOUNCEMENT|NOTIFICATION") String kind,
            @NotBlank @Size(max = 100) String title,
            @NotBlank @Size(max = 500) String message) {
    }

    public record AssistantConfig(boolean enabled, @Size(max = 3000) String instructions) {
    }
}
