package com.videoplatform.security;

import com.videoplatform.exception.RateLimitException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/** Runs before the request body is read, so a refused upload is never written to disk. */
class RequestLimitFilter extends OncePerRequestFilter {

    private static final long MAX_JSON_BYTES = 64 * 1024;
    private static final long MAX_PHOTO_REQUEST_BYTES = 2 * 1024 * 1024;
    private static final long MAX_THUMBNAIL_REQUEST_BYTES = 3 * 1024 * 1024;

    private record Rule(String name, String method, String path, int limit, Duration window) {
    }

    private final RateLimiter limiter;
    private final List<Rule> rules;

    RequestLimitFilter(RateLimiter limiter, RateLimitProperties limits) {
        this.limiter = limiter;
        Duration minute = Duration.ofMinutes(1);
        Duration hour = Duration.ofHours(1);
        rules = List.of(
                new Rule("login", "POST", "/api/auth/login", limits.loginPerMinute(), minute),
                new Rule("register", "POST", "/api/auth/register", limits.registerPerHour(), hour),
                new Rule("guest", "POST", "/api/auth/guest", limits.registerPerHour() * 4, hour),
                new Rule("captcha", "GET", "/api/auth/captcha", limits.captchaPerMinute(), minute),
                // Starting an upload; the chunks that follow are not counted
                new Rule("upload", "POST", "/api/videos/upload(/sessions)?", limits.uploadsPerHour(), hour),
                new Rule("views", "POST", "/api/videos/\\d+/views(/\\d+)?", limits.viewsPerMinute(), minute),
                new Rule("position", "PUT", "/api/me/positions/\\d+", limits.viewsPerMinute(), minute),
                // every request that checks the current password shares one count
                new Rule("password", "PUT", "/api/me/(email|password)", limits.loginPerMinute(), minute),
                new Rule("password", "POST", "/api/me/delete", limits.loginPerMinute(), minute),
                new Rule("feedback", "POST", "/api/feedback", limits.feedbackPerHour(), hour),
                new Rule("assistant", "POST", "/api/assistant", limits.assistantPerHour(), hour),
                new Rule("comment", "POST", "/api/videos/\\d+/comments", limits.commentsPerMinute(), minute),
                new Rule("report", "POST", "/api/videos/\\d+/report", limits.reportsPerHour(), hour),
                new Rule("thumbnail", "PUT", "/api/videos/\\d+/thumbnail", limits.uploadsPerHour(), hour),
                new Rule("forgot", "POST", "/api/auth/forgot-password", limits.resetPerHour(), hour),
                new Rule("reset", "POST", "/api/auth/reset-password", limits.loginPerMinute(), minute));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String type = request.getContentType();
        if (type != null && type.startsWith(MediaType.APPLICATION_JSON_VALUE)
                && request.getContentLengthLong() > MAX_JSON_BYTES) {
            write(response, 413, "The request is too large");
            return;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        // a profile photo is small; refuse anything big before it is written to disk
        if (path.equals("/api/me/avatar") && request.getContentLengthLong() > MAX_PHOTO_REQUEST_BYTES) {
            write(response, 413, "The photo is larger than 1 MB");
            return;
        }
        if (path.matches("/api/videos/\\d+/thumbnail")
                && request.getContentLengthLong() > MAX_THUMBNAIL_REQUEST_BYTES) {
            write(response, 413, "The picture is larger than 2 MB");
            return;
        }
        try {
            for (Rule rule : rules) {
                if (rule.method().equals(request.getMethod()) && path.matches(rule.path())) {
                    limiter.hit(rule.name() + ":" + who(request), rule.limit(), rule.window());
                }
            }
        } catch (RateLimitException e) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()));
            write(response, 429, e.getMessage());
            return;
        }
        chain.doFilter(request, response);
    }

    /** The account when signed in, otherwise the address. */
    private static String who(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt
                ? "user " + jwt.getSubject()
                : request.getRemoteAddr();
    }

    /** The messages are our own fixed text, so no JSON escaping is needed. */
    private static void write(HttpServletResponse response, int status, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + detail + "\"}");
    }
}
