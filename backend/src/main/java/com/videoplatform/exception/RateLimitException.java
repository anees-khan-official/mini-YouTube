package com.videoplatform.exception;

import org.springframework.http.HttpStatus;

public class RateLimitException extends ApiException {

    private final long retryAfterSeconds;

    public RateLimitException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, message(retryAfterSeconds));
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

    private static String message(long seconds) {
        String wait = seconds < 90 ? seconds + " seconds" : (seconds + 59) / 60 + " minutes";
        return "Too many requests. Please try again in " + wait + ".";
    }
}
