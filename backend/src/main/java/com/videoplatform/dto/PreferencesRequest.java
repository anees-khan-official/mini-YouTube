package com.videoplatform.dto;

import jakarta.validation.constraints.NotNull;

public record PreferencesRequest(@NotNull Boolean saveHistory) {
}
