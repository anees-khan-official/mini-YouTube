package com.videoplatform.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code app.rate-limit.*} in application.yml. */
@ConfigurationProperties("app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        int loginPerMinute,
        int loginFailures,
        Duration loginLockout,
        int registerPerHour,
        int captchaPerMinute,
        int uploadsPerHour,
        int viewsPerMinute,
        int feedbackPerHour,
        int assistantPerHour,
        int commentsPerMinute,
        int reportsPerHour,
        int resetPerHour) {
}
