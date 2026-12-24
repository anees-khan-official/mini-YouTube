package com.videoplatform.service;

import java.io.IOException;

/** An FFmpeg failure. The user message is safe to show; the details go to the server log only. */
public class MediaException extends IOException {

    private final String userMessage;
    private final boolean retryable;

    public MediaException(String userMessage, boolean retryable, String details) {
        super(details);
        this.userMessage = userMessage;
        this.retryable = retryable;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
