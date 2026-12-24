package com.videoplatform.controller;

import com.videoplatform.dto.CommentPage;
import com.videoplatform.dto.CommentRequest;
import com.videoplatform.dto.CommentResponse;
import com.videoplatform.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Comments")
public class CommentController {

    private final CommentService comments;

    CommentController(CommentService comments) {
        this.comments = comments;
    }

    @GetMapping("/api/videos/{id}/comments")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Comments of a video, newest first, 20 per page")
    public CommentPage comments(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return comments.comments(id, userId(jwt), page);
    }

    @GetMapping("/api/comments/{id}/replies")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Replies to a comment, oldest first, 20 per page")
    public CommentPage replies(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return comments.replies(id, userId(jwt), page);
    }

    @PostMapping("/api/videos/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Comment, or reply with parentId")
    public CommentResponse add(@PathVariable Long id, @Valid @RequestBody CommentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return comments.add(id, request, userId(jwt));
    }

    @DeleteMapping("/api/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Delete a comment: its author, the video's owner or an admin")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        comments.delete(id, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }
}
