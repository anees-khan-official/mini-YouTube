package com.videoplatform.controller;

import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.ReportRequest;
import com.videoplatform.dto.ReportedVideo;
import com.videoplatform.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@SecurityRequirement(name = "bearer")
@Tag(name = "Reports and admin")
public class ReportController {

    private final ReportService reports;

    ReportController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping("/api/videos/{id}/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Report a video to the admins")
    public void report(@PathVariable Long id, @Valid @RequestBody ReportRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        reports.report(id, request, userId(jwt));
    }

    @GetMapping("/api/admin/reports")
    @Operation(summary = "Reported videos (admin only)")
    public PageResponse<ReportedVideo> open(@RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return reports.open(userId(jwt), page);
    }

    @DeleteMapping("/api/admin/reports/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Dismiss the reports of a video and keep it (admin only)")
    public void dismiss(@PathVariable Long videoId, @AuthenticationPrincipal Jwt jwt) {
        reports.dismiss(videoId, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
