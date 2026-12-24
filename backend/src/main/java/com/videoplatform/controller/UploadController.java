package com.videoplatform.controller;

import com.videoplatform.dto.*;
import com.videoplatform.entity.Category;
import com.videoplatform.service.UploadService;
import com.videoplatform.service.VideoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/videos/upload")
@Tag(name = "Upload")
@SecurityRequirement(name = "bearer")
public class UploadController {

    private final UploadService uploads;
    private final VideoService videos;

    UploadController(UploadService uploads, VideoService videos) {
        this.uploads = uploads;
        this.videos = videos;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a video in one request")
    public VideoResponse upload(@RequestParam("file") MultipartFile file, @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Category category, @AuthenticationPrincipal Jwt jwt) {
        return uploads.upload(file, title, description, category, userId(jwt));
    }

    @GetMapping("/{id}/status")
    @Operation(summary = "Processing status of a video")
    public UploadStatusResponse status(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return videos.status(id, userId(jwt));
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Chunked upload, step 1: start")
    public UploadSessionResponse start(@Valid @RequestBody UploadSessionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return uploads.start(request, userId(jwt));
    }

    @PutMapping(path = "/sessions/{sessionId}", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Chunked upload, step 2: send the next chunk",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                    schema = @Schema(type = "string", format = "binary"))))
    public UploadSessionResponse append(@PathVariable UUID sessionId, @RequestParam long offset,
            HttpServletRequest request, @AuthenticationPrincipal Jwt jwt) throws IOException {
        return uploads.append(sessionId, offset, request.getInputStream(), userId(jwt));
    }

    @GetMapping("/sessions/{sessionId}")
    @Operation(summary = "Chunked upload: how much has arrived (use this to resume)")
    public UploadSessionResponse progress(@PathVariable UUID sessionId, @AuthenticationPrincipal Jwt jwt) {
        return uploads.progress(sessionId, userId(jwt));
    }

    @PostMapping("/sessions/{sessionId}/complete")
    @Operation(summary = "Chunked upload, step 3: finish")
    public VideoResponse complete(@PathVariable UUID sessionId, @AuthenticationPrincipal Jwt jwt) {
        return uploads.complete(sessionId, userId(jwt));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Chunked upload: cancel")
    public void cancel(@PathVariable UUID sessionId, @AuthenticationPrincipal Jwt jwt) {
        uploads.cancel(sessionId, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
