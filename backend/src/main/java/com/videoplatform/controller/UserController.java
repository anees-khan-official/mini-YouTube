package com.videoplatform.controller;

import com.videoplatform.dto.*;
import com.videoplatform.security.CaptchaService;
import com.videoplatform.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Accounts")
public class UserController {

    private final AuthService auth;

    private final CaptchaService captchas;

    UserController(AuthService auth, CaptchaService captchas) {
        this.auth = auth;
        this.captchas = captchas;
    }

    @GetMapping(path = "/captcha", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Picture code for register and login",
            description = "Send the X-Captcha-Id response header as captchaId and the digits in the "
                    + "picture as captchaAnswer. A code works once, for 5 minutes. 204 means switched off.")
    public ResponseEntity<byte[]> captcha() {
        if (!captchas.isEnabled()) {
            return ResponseEntity.noContent().build();
        }
        CaptchaService.Challenge challenge = captchas.issue();
        return ResponseEntity.ok()
                .header("X-Captcha-Id", challenge.id())
                .cacheControl(CacheControl.noStore())
                .body(captchas.render(challenge.code()));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return auth.login(request, http.getRemoteAddr());
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearer")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return auth.currentUser(Long.valueOf(jwt.getSubject()));
    }
}
