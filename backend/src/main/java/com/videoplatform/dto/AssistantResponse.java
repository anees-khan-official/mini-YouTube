package com.videoplatform.dto;

/** {@code ai} is true when Claude wrote the reply, false for a built-in help text. */
public record AssistantResponse(String reply, boolean ai) {
}
