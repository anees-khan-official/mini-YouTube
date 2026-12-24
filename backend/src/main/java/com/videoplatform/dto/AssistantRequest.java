package com.videoplatform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The conversation so far, oldest first; the last message is the new question. */
public record AssistantRequest(@NotEmpty @Size(max = 12) List<@NotNull @Valid Message> messages) {

    public record Message(@NotNull Role role, @NotBlank @Size(max = 2000) String text) {
    }

    public enum Role {
        USER, ASSISTANT
    }
}
