package com.videoplatform.service;

import com.videoplatform.dto.*;
import com.videoplatform.entity.User;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.security.CaptchaService;
import com.videoplatform.security.RateLimitProperties;
import com.videoplatform.security.RateLimiter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final Duration expiry;
    private final CaptchaService captchas;
    private final RateLimiter limiter;
    private final RateLimitProperties limits;
    private final SiteContentService site;
    private final Permissions permissions;

    AuthService(UserRepository users, PasswordEncoder passwords, JwtEncoder jwt,
            @Value("${app.jwt.expiry}") Duration expiry, CaptchaService captchas, RateLimiter limiter,
            RateLimitProperties limits, SiteContentService site, Permissions permissions) {
        this.permissions = permissions;
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
        this.expiry = expiry;
        this.captchas = captchas;
        this.limiter = limiter;
        this.limits = limits;
        this.site = site;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!site.switches().registrationIsOpen()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "New registrations are closed right now");
        }
        captchas.verify(request.captchaId(), request.captchaAnswer());
        // BCrypt only accepts 72 bytes; non-English characters use more than one
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPasswordHash(passwords.encode(request.password()));
        try {
            return tokenFor(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            // two requests for the same email at the same moment: the database index lets only one in
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
    }

    /** Several wrong passwords lock this email for this address, not for its real owner elsewhere. */
    @Transactional
    public AuthResponse login(LoginRequest request, String address) {
        String key = "failed:" + address + " " + request.email().trim().toLowerCase(Locale.ROOT);
        limiter.check(key, limits.loginFailures());
        captchas.verify(request.captchaId(), request.captchaAnswer());

        User user = users.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> !u.isGuest())
                .filter(u -> request.password().getBytes(StandardCharsets.UTF_8).length <= 72)
                .filter(u -> passwords.matches(request.password(), u.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            limiter.record(key, limits.loginLockout());
            log.warn("Failed login from {}", address);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
        }
        if (user.isBlocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is blocked");
        }
        limiter.reset(key);
        user.setLastLoginAt(java.time.Instant.now());
        return tokenFor(user);
    }

    /**
     * A temporary account for a visitor, so a guest can do what an admin allowed guests to do. It has no
     * email or password to sign in with; the token is all it has.
     */
    @Transactional
    public AuthResponse startGuest() {
        if (!permissions.guestsMayAct()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Guests may only watch");
        }
        User user = new User();
        user.setName("Guest");
        user.setEmail("guest-" + java.util.UUID.randomUUID() + "@guest.invalid");
        // nobody knows this password, so the account cannot be signed in to
        user.setPasswordHash(passwords.encode(java.util.UUID.randomUUID().toString()));
        user.setGuest(true);
        return tokenFor(users.save(user));
    }

    public UserResponse currentUser(Long id) {
        return users.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
    }

    /** A fresh login token for the account. */
    AuthResponse tokenFor(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .claim("ver", user.getTokenVersion())
                .issuedAt(now)
                .expiresAt(now.plus(expiry))
                .build();
        String token = jwt.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, UserResponse.from(user));
    }
}
