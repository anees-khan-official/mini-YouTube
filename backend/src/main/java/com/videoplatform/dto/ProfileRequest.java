package com.videoplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** name is the channel name shown to everyone. */
public record ProfileRequest(@NotBlank @Size(max = 150) String name, @Size(max = 1000) String about) {
}
