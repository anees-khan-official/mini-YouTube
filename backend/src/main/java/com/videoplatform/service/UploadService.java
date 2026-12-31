package com.videoplatform.service;

import com.videoplatform.dto.*;
import com.videoplatform.entity.Category;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.UploadSession;
import com.videoplatform.entity.Video;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.*;
import com.videoplatform.service.MediaTypeDetector.MediaType;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

/** Saves uploaded files to disk and creates the video records. */
@Service
public class UploadService {

    private static final Logger log = LoggerFactory.getLogger(UploadService.class);
    private static final int MAX_OPEN_SESSIONS = 5;
    private static final Duration SESSION_LIFETIME = Duration.ofHours(24);

    private final VideoRepository videos;
    private final UserRepository users;
    private final UploadSessionRepository sessions;
    private final VideoService videoService;
    private final StorageService storage;
    private final ApplicationEventPublisher events;
    private final long maxSize;
    private final long chunkSize;
    private final long minFreeSpace;
    /** Stops two requests from writing to the same session at once. */
    private final SiteContentService site;
    private final Permissions permissions;
    private final Map<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();

    UploadService(VideoRepository videos, UserRepository users, UploadSessionRepository sessions,
            VideoService videoService, StorageService storage, ApplicationEventPublisher events,
            @Value("${app.upload.max-size}") DataSize maxSize,
            @Value("${app.upload.chunk-size}") DataSize chunkSize,
            @Value("${app.upload.min-free-space}") DataSize minFreeSpace, SiteContentService site,
            Permissions permissions) {
        this.site = site;
        this.permissions = permissions;
        this.videos = videos;
        this.users = users;
        this.sessions = sessions;
        this.videoService = videoService;
        this.storage = storage;
        this.events = events;
        this.maxSize = maxSize.toBytes();
        this.chunkSize = chunkSize.toBytes();
        this.minFreeSpace = minFreeSpace.toBytes();
    }

    // ---- single request upload

    private void requireUploadsOpen(Long userId) {
        permissions.require(userId, Permissions.Action.UPLOAD);
        if (!site.switches().uploadsAreOpen()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Uploads are switched off right now");
        }
    }

    public VideoResponse upload(MultipartFile file, String title, String description, Category category,
            Long userId) {
        requireUser(userId);
        requireUploadsOpen(userId);
        validateText(title, description);
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The file is empty");
        }
        String name = cleanName(file.getOriginalFilename());
        validateFile(name, file.getSize());

        String temp = "uploads/" + UUID.randomUUID() + ".part";
        try {
            Path path = storage.prepare(temp);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, path);
            }
            return createVideo(temp, name, title, description, category, userId);
        } catch (IOException e) {
            throw saveFailed(e);
        } finally {
            storage.delete(temp); // already moved away when the upload succeeded
        }
    }

    // ---- chunked (resumable) upload

    public UploadSessionResponse start(UploadSessionRequest request, Long userId) {
        requireUser(userId);
        requireUploadsOpen(userId);
        String name = cleanName(request.filename());
        validateFile(name, request.totalSize());
        if (sessions.countByUserIdAndVideoIdIsNull(userId) >= MAX_OPEN_SESSIONS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Finish or cancel your unfinished uploads first");
        }
        UploadSession session = sessions.save(new UploadSession(
                userId, name, request.title().trim(), request.description(), request.category(),
                request.totalSize()));
        try {
            Files.createFile(storage.prepare(partPath(session.getId())));
        } catch (IOException e) {
            sessions.delete(session);
            throw saveFailed(e);
        }
        return toResponse(session);
    }

    public UploadSessionResponse progress(UUID id, Long userId) {
        return toResponse(findSession(id, userId));
    }

    /** Appends one chunk. If the connection drops, the bytes already written are kept. */
    public UploadSessionResponse append(UUID id, long offset, InputStream chunk, Long userId) {
        findSession(id, userId);
        return locked(id, () -> {
            UploadSession session = findSession(id, userId);
            long received = received(session);
            if (session.getVideoId() != null || offset != received) {
                throw new ApiException(HttpStatus.CONFLICT, "Next chunk must start at byte " + received);
            }
            checkSpace(session.getTotalSize() - received);
            long allowed = Math.min(chunkSize, session.getTotalSize() - received);
            Path path = storage.resolve(partPath(id));
            try {
                long written = 0;
                try (OutputStream out = Files.newOutputStream(path, StandardOpenOption.APPEND)) {
                    byte[] buffer = new byte[64 * 1024];
                    for (int n; written <= allowed && (n = chunk.read(buffer)) != -1;) {
                        written += n;
                        if (written <= allowed) {
                            out.write(buffer, 0, n);
                        }
                    }
                }
                if (written > allowed) {
                    try (RandomAccessFile f = new RandomAccessFile(path.toFile(), "rw")) {
                        f.setLength(received);
                    }
                    throw new ApiException(HttpStatus.CONTENT_TOO_LARGE,
                            "Chunk is larger than " + allowed + " bytes");
                }
            } catch (IOException e) {
                throw saveFailed(e);
            }
            return toResponse(session);
        });
    }

    /** Safe to repeat: a finished session returns the same video again. */
    public VideoResponse complete(UUID id, Long userId) {
        findSession(id, userId);
        return locked(id, () -> {
            UploadSession session = findSession(id, userId);
            if (session.getVideoId() != null) {
                return videoService.details(session.getVideoId(), userId);
            }
            long received = received(session);
            if (received != session.getTotalSize()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Upload is not finished. Next chunk must start at byte " + received);
            }
            try {
                VideoResponse video = createVideo(partPath(id), session.getOriginalFilename(),
                        session.getTitle(), session.getDescription(), session.getCategory(), userId);
                session.setVideoId(video.id());
                sessions.save(session);
                return video;
            } catch (ApiException e) {
                // A rejected file can never succeed, so the session is removed
                discard(session);
                throw e;
            } catch (IOException e) {
                throw saveFailed(e);
            }
        });
    }

    public void cancel(UUID id, Long userId) {
        findSession(id, userId);
        locked(id, () -> {
            discard(findSession(id, userId));
            return null;
        });
    }

    /** Removes the unfinished uploads of an account that is being deleted. */
    public void discardAll(Long userId) {
        sessions.findByUserId(userId).forEach(this::discard);
    }

    /** Removes abandoned uploads so they do not fill the disk. */
    @Scheduled(fixedDelayString = "PT1H")
    public void removeExpiredSessions() {
        sessions.findByCreatedAtBefore(Instant.now().minus(SESSION_LIFETIME)).forEach(this::discard);
    }

    // ---- shared steps

    private VideoResponse createVideo(String temp, String name, String title, String description,
            Category category, Long userId) throws IOException {
        Path source = storage.resolve(temp);
        MediaType type = MediaTypeDetector.detect(source)
                .orElseThrow(() -> new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "The file is not a valid video"));

        String storedName = UUID.randomUUID() + "." + type.extension;
        String relative = "originals/" + storedName;
        long size = Files.size(source);
        Files.move(source, storage.prepare(relative), StandardCopyOption.ATOMIC_MOVE);

        Video video = new Video();
        video.setTitle(title.trim());
        video.setDescription(description);
        video.setCategory(category == null ? Category.OTHER : category);
        video.setOriginalFilename(name);
        video.setStoredFilename(storedName);
        video.setStoragePath(relative);
        video.setMimeType(type.mimeType);
        video.setFileSize(size);
        video.setUploadedBy(users.getReferenceById(userId));
        // Browsers can play these as they are, so they are public at once. Other formats
        // become public when FFmpeg has converted them.
        if (type == MediaType.MP4 || type == MediaType.WEBM) {
            video.setStreamingStatus(StreamingStatus.AVAILABLE);
        }
        try {
            videos.saveAndFlush(video);
        } catch (RuntimeException e) {
            storage.delete(relative);
            throw e;
        }
        log.info("Video {} uploaded by user {}", video.getId(), userId);
        events.publishEvent(new VideoUploaded(video.getId()));
        return videoService.details(video.getId(), userId);
    }

    private void requireUser(Long userId) {
        if (!users.existsById(userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Account no longer exists");
        }
    }

    private void validateText(String title, String description) {
        if (title == null || title.isBlank() || title.length() > 255) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Title is required (up to 255 characters)");
        }
        if (description != null && description.length() > 5000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Description is too long (up to 5000 characters)");
        }
    }

    private void validateFile(String name, long size) {
        if (!MediaTypeDetector.hasVideoExtension(name)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only video files are allowed");
        }
        if (size > maxSize) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE,
                    "File is larger than " + maxSize / (1024 * 1024) + " MB");
        }
        checkSpace(size);
    }

    private void checkSpace(long needed) {
        try {
            if (storage.usableSpace() - needed < minFreeSpace) {
                throw new ApiException(HttpStatus.INSUFFICIENT_STORAGE, "Not enough disk space on the server");
            }
        } catch (IOException e) {
            throw saveFailed(e);
        }
    }

    /** The client's name is kept for display only and never used as a path. */
    private static String cleanName(String name) {
        String base = name == null ? "" : name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        return base.length() > 255 ? base.substring(base.length() - 255) : base;
    }

    private UploadSession findSession(UUID id, Long userId) {
        return sessions.findById(id)
                .filter(s -> s.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Upload session not found"));
    }

    private <T> T locked(UUID id, Supplier<T> work) {
        ReentrantLock lock = locks.computeIfAbsent(id, key -> new ReentrantLock());
        if (!lock.tryLock()) {
            throw new ApiException(HttpStatus.CONFLICT, "This upload is busy, try again");
        }
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
    }

    private static String partPath(UUID id) {
        return "uploads/" + id + ".part";
    }

    private long received(UploadSession session) {
        if (session.getVideoId() != null) {
            return session.getTotalSize();
        }
        try {
            // The file on disk is the truth, even after an interrupted request
            return Files.size(storage.resolve(partPath(session.getId())));
        } catch (IOException e) {
            throw saveFailed(e);
        }
    }

    private UploadSessionResponse toResponse(UploadSession s) {
        return new UploadSessionResponse(s.getId(), received(s), s.getTotalSize(), chunkSize, s.getVideoId());
    }

    private void discard(UploadSession session) {
        storage.delete(partPath(session.getId()));
        sessions.delete(session);
        locks.remove(session.getId());
    }

    private static ApiException saveFailed(IOException e) {
        log.error("Could not save upload", e);
        return new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the file");
    }
}
