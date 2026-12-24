package com.videoplatform.controller;

import com.videoplatform.dto.PlaylistRequest;
import com.videoplatform.dto.PlaylistResponse;
import com.videoplatform.dto.PlaylistSummary;
import com.videoplatform.service.PlaylistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/playlists")
@SecurityRequirement(name = "bearer")
@Tag(name = "Playlists")
public class PlaylistController {

    private final PlaylistService playlists;

    PlaylistController(PlaylistService playlists) {
        this.playlists = playlists;
    }

    @GetMapping
    @Operation(summary = "Your playlists; videoId marks the ones that hold that video")
    public List<PlaylistSummary> list(@RequestParam(required = false) Long videoId,
            @AuthenticationPrincipal Jwt jwt) {
        return playlists.list(userId(jwt), videoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlaylistSummary create(@Valid @RequestBody PlaylistRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return playlists.create(userId(jwt), request);
    }

    @GetMapping("/{id}")
    public PlaylistResponse get(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal Jwt jwt) {
        return playlists.get(id, userId(jwt), page, size);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Rename")
    public void rename(@PathVariable Long id, @Valid @RequestBody PlaylistRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        playlists.rename(id, request.name(), userId(jwt));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        playlists.delete(id, userId(jwt));
    }

    @PutMapping("/{id}/videos/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@PathVariable Long id, @PathVariable Long videoId, @AuthenticationPrincipal Jwt jwt) {
        playlists.add(id, videoId, userId(jwt));
    }

    @DeleteMapping("/{id}/videos/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, @PathVariable Long videoId, @AuthenticationPrincipal Jwt jwt) {
        playlists.remove(id, videoId, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
