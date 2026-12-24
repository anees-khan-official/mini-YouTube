package com.videoplatform.dto;

import jakarta.validation.constraints.Min;

/** Seconds into a video; 0 means from the start. */
public record Position(@Min(0) long seconds) {
}
