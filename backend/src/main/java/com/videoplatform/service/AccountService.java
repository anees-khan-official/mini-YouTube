package com.videoplatform.service;

import com.videoplatform.dto.AuthResponse;
import com.videoplatform.dto.ProfileRequest;
import com.videoplatform.dto.UserResponse;
import com.videoplatform.entity.User;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/** What an account can change about itself. */
@Service
@Transactional
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final long MAX_PHOTO_BYTES = 1024 * 1024;
    private static final int MAX_PHOTO_SIDE = 4096;
    private static final int AVATAR_SIDE = 256;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AuthService auth;
    private final VideoService videos;
    private final UploadService uploads;
    private final StorageService storage;

    AccountService(UserRepository users, PasswordEncoder passwords, AuthService auth, VideoService videos,
            UploadService uploads, StorageService storage) {
        this.users = users;
        this.passwords = passwords;
        this.auth = auth;
        this.videos = videos;
        this.uploads = uploads;
        this.storage = storage;
    }

    public UserResponse updateProfile(Long userId, ProfileRequest request) {
        User user = find(userId);
        user.setName(request.name().strip());
        String about = request.about() == null ? "" : request.about().strip();
        user.setAbout(about.isEmpty() ? null : about);
        return UserResponse.from(user);
    }

    /**
     * The picture is drawn again as a small square JPEG, so nothing else that was in the file
     * (camera details, location) is kept.
     */
    public UserResponse setAvatar(Long userId, MultipartFile file) {
        User user = find(userId);
        BufferedImage source = readPhoto(file);
        int side = Math.min(source.getWidth(), source.getHeight());
        int left = (source.getWidth() - side) / 2;
        int top = (source.getHeight() - side) / 2;
        BufferedImage square = new BufferedImage(AVATAR_SIDE, AVATAR_SIDE, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = square.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // white behind transparent pictures
        graphics.drawImage(source, 0, 0, AVATAR_SIDE, AVATAR_SIDE, left, top, left + side, top + side,
                Color.WHITE, null);
        graphics.dispose();

        String path = "avatars/" + UUID.randomUUID() + ".jpg";
        try {
            ImageIO.write(square, "jpg", storage.prepare(path).toFile());
        } catch (IOException e) {
            log.error("Could not save a profile photo", e);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the photo");
        }
        replaceAvatar(user, path);
        return UserResponse.from(user);
    }

    public UserResponse removeAvatar(Long userId) {
        User user = find(userId);
        replaceAvatar(user, null);
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public Path avatar(Long userId) {
        String path = users.findById(userId).map(User::getAvatarPath).orElse(null);
        if (path == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No photo");
        }
        return storage.resolve(path);
    }

    public UserResponse changeEmail(Long userId, String email, String password) {
        User user = confirmed(userId, password);
        String next = email.strip().toLowerCase(Locale.ROOT);
        if (!next.equalsIgnoreCase(user.getEmail()) && users.existsByEmailIgnoreCase(next)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
        user.setEmail(next);
        return UserResponse.from(user);
    }

    /** Signs out every other device; the caller gets a new token. */
    public AuthResponse changePassword(Long userId, String currentPassword, String newPassword) {
        User user = confirmed(userId, currentPassword);
        // BCrypt only accepts 72 bytes; non-English characters use more than one
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        user.setPasswordHash(passwords.encode(newPassword));
        return endOtherSessions(userId);
    }

    public AuthResponse endOtherSessions(Long userId) {
        User user = find(userId);
        user.endSessions();
        return auth.tokenFor(user);
    }

    public UserResponse setSaveHistory(Long userId, boolean saveHistory) {
        User user = find(userId);
        user.setSaveHistory(saveHistory);
        return UserResponse.from(user);
    }

    /** Removes the account with its videos; this cannot be undone. */
    public void delete(Long userId, String password) {
        User user = confirmed(userId, password);
        uploads.discardAll(userId);
        videos.deleteAllOf(userId);
        replaceAvatar(user, null);
        users.delete(user);
        log.info("Account {} was deleted by its owner", userId);
    }

    private User find(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
    }

    /** A wrong password is 400 and not 401: the login itself is still good. */
    private User confirmed(Long userId, String password) {
        User user = find(userId);
        if (password.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Wrong password");
        }
        return user;
    }

    /** The old file is removed only once the change has really been saved. */
    private void replaceAvatar(User user, String path) {
        String old = user.getAvatarPath();
        user.setAvatarPath(path);
        if (old != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storage.delete(old);
                }
            });
        }
    }

    private static BufferedImage readPhoto(MultipartFile file) {
        if (file.getSize() > MAX_PHOTO_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "The photo is larger than 1 MB");
        }
        ApiException notAPhoto = new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Choose a JPEG or PNG picture");
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw notAPhoto;
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw notAPhoto;
                }
                reader.setInput(in);
                // checked before decoding, so a tiny file cannot claim a huge picture
                if (reader.getWidth(0) > MAX_PHOTO_SIDE || reader.getHeight(0) > MAX_PHOTO_SIDE) {
                    throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "The picture is too large");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw notAPhoto; // damaged file
        }
    }
}
