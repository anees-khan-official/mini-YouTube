package com.videoplatform.controller;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import io.swagger.v3.oas.annotations.Operation;
import com.videoplatform.dto.*;
import com.videoplatform.entity.Category;
import com.videoplatform.entity.VideoLength;
import com.videoplatform.entity.VideoSort;
import com.videoplatform.service.VideoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/videos")
@Tag(name = "Videos")
public class VideoController {

    private final VideoService videos;

    VideoController(VideoService videos) {
        this.videos = videos;
    }

    @GetMapping
    public PageResponse<VideoResponse> catalogue(@RequestParam(required = false) Category category,
            @RequestParam(required = false) VideoLength length,
            @RequestParam(defaultValue = "LATEST") VideoSort sort,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return videos.catalogue(category, length, sort, page, size);
    }

    @GetMapping("/search")
    public PageResponse<VideoResponse> search(@RequestParam String query,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) VideoLength length,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return videos.search(query, category, length, page, size);
    }

    @GetMapping("/my-videos")
    @SecurityRequirement(name = "bearer")
    public PageResponse<VideoResponse> myVideos(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return videos.myVideos(userId(jwt), page, size);
    }

    @GetMapping("/{id}")
    @SecurityRequirement(name = "bearer")
    public VideoResponse details(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return videos.details(id, userId(jwt));
    }

    @PostMapping("/{id}/views")
    @SecurityRequirement(name = "bearer")
    public ViewCountResponse view(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return videos.recordView(id, userId(jwt));
    }

    @PostMapping("/{id}/views/{viewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void watched(@PathVariable Long id, @PathVariable Long viewId,
            @Valid @RequestBody WatchedRequest request) {
        videos.recordWatched(id, viewId, request);
    }

    @PostMapping("/{id}/reprocess")
    @SecurityRequirement(name = "bearer")
    public VideoResponse reprocess(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return videos.reprocess(id, userId(jwt));
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearer")
    public VideoResponse update(@PathVariable Long id, @Valid @RequestBody VideoUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return videos.update(id, request, userId(jwt));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "bearer")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        videos.delete(id, userId(jwt));
    }

    /** Null for guests. */
    @PutMapping(path = "/{id}/thumbnail", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Use your own picture (JPEG or PNG, up to 2 MB); owner or admin")
    public VideoResponse setThumbnail(@PathVariable Long id, @RequestParam MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) {
        return videos.setThumbnail(id, file, userId(jwt));
    }

    @DeleteMapping("/{id}/thumbnail")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Go back to the picture taken from the video")
    public VideoResponse removeThumbnail(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return videos.removeThumbnail(id, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }
}
