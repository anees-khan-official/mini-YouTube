package com.videoplatform.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/**
 * Signed, expiring links for private media. A video element cannot send an Authorization
 * header, so the permission travels in the URL. It opens one video only and is not a login token.
 */
@Component
public class MediaLinks {

    private static final Duration LIFETIME = Duration.ofHours(6);

    private final SecretKey key;

    MediaLinks(SecretKey key) {
        this.key = key;
    }

    public String signedQuery(long videoId) {
        long expires = Instant.now().plus(LIFETIME).getEpochSecond();
        return "?expires=" + expires + "&signature=" + sign(videoId, expires);
    }

    public boolean isValid(long videoId, Long expires, String signature) {
        return expires != null && signature != null
                && expires > Instant.now().getEpochSecond()
                && MessageDigest.isEqual(sign(videoId, expires).getBytes(StandardCharsets.UTF_8),
                        signature.getBytes(StandardCharsets.UTF_8));
    }

    /** Lets the player that started a view report how long it was watched, and nobody else. */
    public String viewKey(long viewId) {
        return hmac("view:" + viewId);
    }

    public boolean isViewKey(long viewId, String key) {
        return MessageDigest.isEqual(viewKey(viewId).getBytes(StandardCharsets.UTF_8),
                key.getBytes(StandardCharsets.UTF_8));
    }

    /** Password reset codes are stored like this, never as they are. */
    public String resetCodeHash(long userId, String code) {
        return hmac("reset:" + userId + ":" + code);
    }

    private String sign(long videoId, long expires) {
        return hmac("media:" + videoId + ":" + expires);
    }

    private String hmac(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
