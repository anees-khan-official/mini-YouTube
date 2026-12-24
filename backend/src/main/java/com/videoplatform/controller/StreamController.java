package com.videoplatform.controller;

import com.videoplatform.exception.ApiException;
import com.videoplatform.service.ByteRange;
import com.videoplatform.service.StreamingService;
import com.videoplatform.service.VideoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/videos")
@Tag(name = "Streaming")
public class StreamController {

    private static final Logger log = LoggerFactory.getLogger(StreamController.class);

    private final VideoService videos;
    private final StreamingService streaming;

    StreamController(VideoService videos, StreamingService streaming) {
        this.videos = videos;
        this.streaming = streaming;
    }

    @GetMapping("/{id}/thumbnail")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Picture taken from the video")
    public ResponseEntity<Resource> thumbnail(@PathVariable Long id,
            @RequestParam(required = false) Long expires,
            @RequestParam(required = false) String signature,
            @AuthenticationPrincipal Jwt jwt) {
        Path file = videos.thumbnail(id, userId(jwt), expires, signature);
        if (!Files.isRegularFile(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Thumbnail file not found");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(new FileSystemResource(file));
    }

    @GetMapping("/{id}/playlist.m3u8")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "HLS master playlist")
    public ResponseEntity<Resource> masterPlaylist(@PathVariable Long id,
            @RequestParam(required = false) Long expires,
            @RequestParam(required = false) String signature,
            @AuthenticationPrincipal Jwt jwt) {
        return hlsFile(videos.hlsFile(id, userId(jwt), expires, signature, "master.m3u8"));
    }

    @GetMapping("/{id}/{resolution:\\d{3,4}p|\\d{1,2}p}/{file:playlist\\.m3u8|segment_\\d+\\.ts}")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "HLS rendition playlist or segment")
    public ResponseEntity<Resource> rendition(@PathVariable Long id, @PathVariable String resolution,
            @PathVariable String file,
            @RequestParam(required = false) Long expires,
            @RequestParam(required = false) String signature,
            @AuthenticationPrincipal Jwt jwt) {
        return hlsFile(videos.hlsFile(id, userId(jwt), expires, signature, resolution + "/" + file));
    }

    private static ResponseEntity<Resource> hlsFile(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Not found");
        }
        boolean playlist = file.toString().endsWith(".m3u8");
        // Segments never change once written; playlists are checked again sooner
        CacheControl cache = CacheControl.maxAge(playlist ? Duration.ofMinutes(1) : Duration.ofDays(1))
                .cachePrivate();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(playlist ? "application/vnd.apple.mpegurl" : "video/mp2t"))
                .cacheControl(cache)
                .body(new FileSystemResource(file));
    }

    private static Long userId(Jwt jwt) {
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }

    @GetMapping("/{id}/stream")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Play the original file; supports HTTP Range requests")
    public void stream(@PathVariable Long id,
            @RequestParam(required = false) Long expires,
            @RequestParam(required = false) String signature,
            @RequestHeader(name = HttpHeaders.RANGE, required = false) String rangeHeader,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        VideoService.Media media = videos.media(id, userId(jwt), expires, signature);
        if (!Files.isRegularFile(media.file())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Video file not found");
        }
        long size = Files.size(media.file());
        response.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");

        ByteRange range;
        try {
            range = ByteRange.parse(rangeHeader, size);
        } catch (ByteRange.Unsatisfiable e) {
            response.setStatus(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE.value());
            response.setHeader(HttpHeaders.CONTENT_RANGE, "bytes */" + size);
            return;
        }
        if (range == null) {
            range = new ByteRange(0, size - 1);
        } else {
            response.setStatus(HttpStatus.PARTIAL_CONTENT.value());
            response.setHeader(HttpHeaders.CONTENT_RANGE,
                    "bytes " + range.start() + "-" + range.end() + "/" + size);
        }
        response.setContentType(media.mimeType());
        response.setContentLengthLong(range.length());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, max-age=3600");

        if ("HEAD".equals(request.getMethod())) {
            return;
        }
        try {
            streaming.write(media.file(), range, response.getOutputStream());
        } catch (IOException e) {
            // Normal when the viewer seeks or closes the page
            log.debug("Stopped streaming video {}: {}", id, e.getMessage());
        }
    }
}
