package com.videoplatform.controller;

import com.videoplatform.dto.*;
import com.videoplatform.security.CaptchaService;
import com.videoplatform.service.AuthService;
import com.videoplatform.service.PasswordResetService;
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

    private final PasswordResetService resets;

    UserController(AuthService auth, CaptchaService captchas, PasswordResetService resets) {
        this.resets = resets;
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

    @PostMapping("/guest")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "A temporary guest account, when an admin allowed guests to do more than watch")
    public AuthResponse guest() {
        return auth.startGuest();
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return auth.login(request, http.getRemoteAddr());
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Email a 6 digit code",
            description = "Answers the same whether or not the address has an account. Needs the picture "
                    + "code, like login. Without MAIL_HOST the code is written to the backend log.")
    public ForgotPasswordResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return resets.sendCode(request);
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password with the emailed code; signs out other devices")
    public AuthResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        return resets.reset(request, http.getRemoteAddr());
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearer")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return auth.currentUser(Long.valueOf(jwt.getSubject()));
    }
}
