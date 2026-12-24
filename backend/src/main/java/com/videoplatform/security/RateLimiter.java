package com.videoplatform.security;

import com.videoplatform.exception.RateLimitException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Counts events per key in fixed time windows. Kept in memory: right for one backend instance,
 * and the counts start again after a restart.
 */
@Component
public class RateLimiter {

    private record Window(int count, Instant end) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final boolean enabled;

    RateLimiter(@Value("${app.rate-limit.enabled}") boolean enabled) {
        this.enabled = enabled;
    }

    /** Counts one event and rejects it when there have been more than {@code limit}. */
    public void hit(String key, int limit, Duration length) {
        if (enabled) {
            Window window = count(key, length);
            if (window.count() > limit) {
                throw tooMany(window);
            }
        }
    }

    /** Rejects without counting, for limits on failures. */
    public void check(String key, int limit) {
        Window window = windows.get(key);
        if (enabled && window != null && window.count() >= limit && window.end().isAfter(Instant.now())) {
            throw tooMany(window);
        }
    }

    public void record(String key, Duration length) {
        count(key, length);
    }

    public void reset(String key) {
        windows.remove(key);
    }

    private Window count(String key, Duration length) {
        Instant now = Instant.now();
        return windows.compute(key, (k, old) -> old == null || !old.end().isAfter(now)
                ? new Window(1, now.plus(length))
                : new Window(old.count() + 1, old.end()));
    }

    private static RateLimitException tooMany(Window window) {
        return new RateLimitException(Math.max(Duration.between(Instant.now(), window.end()).toSeconds(), 1));
    }

    @Scheduled(fixedDelayString = "PT10M")
    void removeOld() {
        Instant now = Instant.now();
        windows.values().removeIf(window -> !window.end().isAfter(now));
    }
}
