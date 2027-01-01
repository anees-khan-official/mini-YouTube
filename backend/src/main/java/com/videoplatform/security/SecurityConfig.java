package com.videoplatform.security;

import com.videoplatform.service.Permissions;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import com.videoplatform.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, RateLimiter limiter, RateLimitProperties limits,
            Permissions permissions) throws Exception {
        // watching is open to guests until an admin switches it off (Roles & Permissions)
        AuthorizationManager<RequestAuthorizationContext> watching = (authentication, context) -> {
            Authentication who = authentication.get();
            boolean signedIn = who != null && who.isAuthenticated() && !(who instanceof AnonymousAuthenticationToken);
            Long userId = null;
            if (signedIn) {
                try {
                    userId = Long.valueOf(who.getName());
                } catch (NumberFormatException e) {
                    signedIn = false;
                }
            }
            return new AuthorizationDecision(permissions.can(userId, Permissions.Action.WATCH));
        };
        return http
                // Token in the Authorization header, no cookies, so CSRF does not apply
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/captcha", "/api/auth/guest").permitAll()
                        .requestMatchers("/api/auth/forgot-password", "/api/auth/reset-password").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/health", "/error").permitAll()
                        // guests get the built-in answers; the AI is for signed-in accounts
                        .requestMatchers("/api/assistant").permitAll()
                        // the texts an admin edits are read by every visitor
                        .requestMatchers(HttpMethod.GET, "/api/site-content", "/api/manifest.webmanifest", "/api/announcements", "/api/permissions").permitAll()
                        .requestMatchers("/api/videos/my-videos", "/api/videos/upload/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/videos/*/views", "/api/videos/*/views/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/videos", "/api/videos/**", "/api/users/**",
                                "/api/comments/*/replies").access(watching)
                        // the same reads without the body
                        .requestMatchers(HttpMethod.HEAD, "/api/videos/**").access(watching)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
                // No CORS setup on purpose: other websites get no permission to read this API
                .addFilterAfter(new RequestLimitFilter(limiter, limits), BearerTokenAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecretKey jwtKey(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key, UserRepository users) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), stillSignedIn(users)));
        return decoder;
    }

    /** Refuses the tokens of deleted accounts and those from before a password change. */
    private static OAuth2TokenValidator<Jwt> stillSignedIn(UserRepository users) {
        return token -> {
            Number claim = token.getClaim("ver");
            int version = claim == null ? 0 : claim.intValue();
            boolean current = users.findById(Long.valueOf(token.getSubject()))
                    .map(user -> user.getTokenVersion() == version && !user.isBlocked())
                    .orElse(false);
            return current ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "You have been signed out", null));
        };
    }
}
