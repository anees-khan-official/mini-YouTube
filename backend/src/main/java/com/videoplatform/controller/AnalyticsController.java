package com.videoplatform.controller;

import com.videoplatform.dto.AnalyticsResponse;
import com.videoplatform.service.AnalyticsService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Only ever the signed-in account's own numbers. */
@RestController
@RequestMapping("/api/me/analytics")
@Tag(name = "Analytics")
@SecurityRequirement(name = "bearer")
public class AnalyticsController {

    private final AnalyticsService analytics;

    AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping
    public AnalyticsResponse analytics(@RequestParam(defaultValue = "UTC") String zone,
            @RequestParam(defaultValue = "7") int days, @AuthenticationPrincipal Jwt jwt) {
        return analytics.forChannel(Long.valueOf(jwt.getSubject()), zone, days);
    }
}
