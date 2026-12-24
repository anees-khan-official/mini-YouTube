package com.videoplatform.controller;

import com.videoplatform.dto.*;
import com.videoplatform.service.AccountService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Settings")
public class AccountController {

    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PutMapping("/api/me/profile")
    @SecurityRequirement(name = "bearer")
    public UserResponse profile(@Valid @RequestBody ProfileRequest request, @AuthenticationPrincipal Jwt jwt) {
        return accounts.updateProfile(userId(jwt), request);
    }

    @PutMapping(path = "/api/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SecurityRequirement(name = "bearer")
    public UserResponse avatar(@RequestParam MultipartFile file, @AuthenticationPrincipal Jwt jwt) {
        return accounts.setAvatar(userId(jwt), file);
    }

    @DeleteMapping("/api/me/avatar")
    @SecurityRequirement(name = "bearer")
    public UserResponse removeAvatar(@AuthenticationPrincipal Jwt jwt) {
        return accounts.removeAvatar(userId(jwt));
    }

    @GetMapping(path = "/api/users/{id}/avatar", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<Resource> photo(@PathVariable Long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(new FileSystemResource(accounts.avatar(id)));
    }

    @PutMapping("/api/me/email")
    @SecurityRequirement(name = "bearer")
    public UserResponse email(@Valid @RequestBody EmailRequest request, @AuthenticationPrincipal Jwt jwt) {
        return accounts.changeEmail(userId(jwt), request.email(), request.password());
    }

    @PutMapping("/api/me/password")
    @SecurityRequirement(name = "bearer")
    public AuthResponse password(@Valid @RequestBody PasswordRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return accounts.changePassword(userId(jwt), request.currentPassword(), request.newPassword());
    }

    @PostMapping("/api/me/sign-out-others")
    @SecurityRequirement(name = "bearer")
    public AuthResponse signOutOthers(@AuthenticationPrincipal Jwt jwt) {
        return accounts.endOtherSessions(userId(jwt));
    }

    @PutMapping("/api/me/preferences")
    @SecurityRequirement(name = "bearer")
    public UserResponse preferences(@Valid @RequestBody PreferencesRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return accounts.setSaveHistory(userId(jwt), request.saveHistory());
    }

    @PostMapping("/api/me/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "bearer")
    public void delete(@Valid @RequestBody ConfirmRequest request, @AuthenticationPrincipal Jwt jwt) {
        accounts.delete(userId(jwt), request.password());
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
