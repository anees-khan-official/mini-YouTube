package com.videoplatform.service;

import com.videoplatform.dto.AuthResponse;
import com.videoplatform.dto.ForgotPasswordRequest;
import com.videoplatform.dto.ForgotPasswordResponse;
import com.videoplatform.dto.ResetPasswordRequest;
import com.videoplatform.entity.User;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.security.CaptchaService;
import com.videoplatform.security.MediaLinks;
import com.videoplatform.security.RateLimitProperties;
import com.videoplatform.security.RateLimiter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Forgot password": a 6 digit code goes to the account's email address. It works for
 * 15 minutes and 5 tries.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration LIFETIME = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 5;

    private final JdbcClient jdbc;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AuthService auth;
    private final CaptchaService captchas;
    private final RateLimiter limiter;
    private final RateLimitProperties limits;
    private final MediaLinks signer;
    private final Mailer mailer;
    private final SecureRandom random = new SecureRandom();

    PasswordResetService(JdbcClient jdbc, UserRepository users, PasswordEncoder passwords, AuthService auth,
            CaptchaService captchas, RateLimiter limiter, RateLimitProperties limits, MediaLinks signer,
            Mailer mailer) {
        this.jdbc = jdbc;
        this.users = users;
        this.passwords = passwords;
        this.auth = auth;
        this.captchas = captchas;
        this.limiter = limiter;
        this.limits = limits;
        this.signer = signer;
        this.mailer = mailer;
    }

    @Transactional
    public ForgotPasswordResponse sendCode(ForgotPasswordRequest request) {
        captchas.verify(request.captchaId(), request.captchaAnswer());
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        // counted for any address, with an account or not
        limiter.hit("reset-email:" + email, limits.resetPerHour(), Duration.ofHours(1));
        users.findByEmailIgnoreCase(email).ifPresent(this::newCode);
        return new ForgotPasswordResponse(mailer.isConfigured());
    }

    /** Wrong tries have to stay counted although the request fails, hence noRollbackFor. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse reset(ResetPasswordRequest request, String address) {
        // BCrypt only accepts 72 bytes; non-English characters use more than one
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        User user = users.findByEmailIgnoreCase(email).orElseThrow(PasswordResetService::wrongCode);
        // the try is counted first, in the same statement, so parallel guesses cannot get more
        String hash = jdbc.sql("""
                        update password_resets set attempts = attempts + 1
                        where user_id = :user and attempts < :max and expires_at > :now returning code_hash""")
                .param("user", user.getId())
                .param("max", MAX_ATTEMPTS)
                .param("now", OffsetDateTime.now())
                .query(String.class)
                .optional()
                .orElseThrow(PasswordResetService::wrongCode);
        if (!MessageDigest.isEqual(hash.getBytes(StandardCharsets.UTF_8),
                signer.resetCodeHash(user.getId(), request.code()).getBytes(StandardCharsets.UTF_8))) {
            throw wrongCode();
        }
        forget(user.getId());
        user.setPasswordHash(passwords.encode(request.newPassword()));
        user.endSessions();
        limiter.reset("failed:" + address + " " + email);
        return auth.tokenFor(user);
    }

    /** Also used when the password or email changes some other way. */
    @Transactional
    public void forget(Long userId) {
        jdbc.sql("delete from password_resets where user_id = :user").param("user", userId).update();
    }

    private void newCode(User user) {
        // at most one email a minute, so the button cannot be used to flood someone
        long recent = jdbc.sql("select count(*) from password_resets where user_id = :user and created_at > :since")
                .param("user", user.getId())
                .param("since", OffsetDateTime.now().minusMinutes(1))
                .query(Long.class)
                .single();
        if (recent > 0) {
            return;
        }
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        jdbc.sql("""
                        insert into password_resets (user_id, code_hash, expires_at, created_at)
                        values (:user, :hash, :expires, :created)
                        on conflict (user_id) do update set code_hash = excluded.code_hash,
                            expires_at = excluded.expires_at, created_at = excluded.created_at, attempts = 0""")
                .param("user", user.getId())
                .param("hash", signer.resetCodeHash(user.getId(), code))
                .param("expires", OffsetDateTime.now().plus(LIFETIME))
                .param("created", OffsetDateTime.now())
                .update();
        if (mailer.isConfigured()) {
            mailer.send(user.getEmail(), "Your MiniTube password code",
                    "Hello " + user.getName() + ",\n\nYour code to set a new password is: " + code
                            + "\n\nIt works for 15 minutes. If you did not ask for it, ignore this email: "
                            + "your password has not changed.\n");
        } else {
            log.warn("Email is not set up (MAIL_HOST). Password reset code for {}: {}", user.getEmail(), code);
        }
    }

    private static ApiException wrongCode() {
        return new ApiException(HttpStatus.BAD_REQUEST, "That code is wrong or has expired");
    }
}
