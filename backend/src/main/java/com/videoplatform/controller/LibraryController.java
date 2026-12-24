package com.videoplatform.controller;

import com.videoplatform.dto.*;
import com.videoplatform.service.LibraryService;
import com.videoplatform.service.LibraryService.Shelf;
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
@RequestMapping("/api")
@Tag(name = "Library")
@SecurityRequirement(name = "bearer")
public class LibraryController {

    private final LibraryService library;

    LibraryController(LibraryService library) {
        this.library = library;
    }

    @GetMapping("/videos/{id}/reactions")
    public ReactionsResponse reactions(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.reactions(id, userId(jwt));
    }

    @PutMapping("/videos/{id}/like")
    public ReactionsResponse like(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.like(id, userId(jwt), true);
    }

    @DeleteMapping("/videos/{id}/like")
    public ReactionsResponse unlike(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.like(id, userId(jwt), false);
    }

    @PutMapping("/videos/{id}/watch-later")
    public ReactionsResponse save(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.watchLater(id, userId(jwt), true);
    }

    @DeleteMapping("/videos/{id}/watch-later")
    public ReactionsResponse unsave(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.watchLater(id, userId(jwt), false);
    }

    @GetMapping("/users/{id}/subscription")
    public SubscriptionResponse subscription(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.subscription(id, userId(jwt));
    }

    @PutMapping("/users/{id}/subscription")
    public SubscriptionResponse subscribe(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.subscribe(id, userId(jwt), true);
    }

    @DeleteMapping("/users/{id}/subscription")
    public SubscriptionResponse unsubscribe(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return library.subscribe(id, userId(jwt), false);
    }

    @GetMapping("/me/liked")
    public PageResponse<VideoResponse> liked(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return library.shelf(Shelf.LIKED, userId(jwt), page, size);
    }

    @GetMapping("/me/watch-later")
    public PageResponse<VideoResponse> watchLater(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return library.shelf(Shelf.WATCH_LATER, userId(jwt), page, size);
    }

    @GetMapping("/me/history")
    public PageResponse<VideoResponse> history(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return library.shelf(Shelf.HISTORY, userId(jwt), page, size);
    }

    @DeleteMapping("/me/history")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearHistory(@AuthenticationPrincipal Jwt jwt) {
        library.clearHistory(userId(jwt));
    }

    @GetMapping("/me/subscriptions")
    public List<ChannelResponse> subscriptions(@AuthenticationPrincipal Jwt jwt) {
        return library.subscriptions(userId(jwt));
    }

    @GetMapping("/me/subscriptions/videos")
    public PageResponse<VideoResponse> subscriptionVideos(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return library.shelf(Shelf.SUBSCRIPTIONS, userId(jwt), page, size);
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public void feedback(@Valid @RequestBody FeedbackRequest request, @AuthenticationPrincipal Jwt jwt) {
        library.feedback(userId(jwt), request.message());
    }

    /** Null for guests. */
    @GetMapping("/me/positions/{videoId}")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Where you stopped in a video")
    public Position position(@PathVariable Long videoId, @AuthenticationPrincipal Jwt jwt) {
        return library.position(videoId, userId(jwt));
    }

    @PutMapping("/me/positions/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "bearer")
    public void savePosition(@PathVariable Long videoId, @Valid @RequestBody Position position,
            @AuthenticationPrincipal Jwt jwt) {
        library.savePosition(videoId, userId(jwt), position.seconds());
    }

    private static Long userId(Jwt jwt) {
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }
}
