package com.videoplatform.service;

import com.videoplatform.entity.Video;
import com.videoplatform.repository.VideoRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

/** Takes a picture from each video and reads its length, using FFmpeg. */
@Service
public class ThumbnailService {

    private static final Logger log = LoggerFactory.getLogger(ThumbnailService.class);
    private static final Duration TIMEOUT = Duration.ofMinutes(1);

    private final VideoRepository videos;
    private final StorageService storage;
    private final MediaTools tools;
    private final boolean backfill;

    ThumbnailService(VideoRepository videos, StorageService storage, MediaTools tools,
            @Value("${app.media.backfill}") boolean backfill) {
        this.videos = videos;
        this.storage = storage;
        this.tools = tools;
        this.backfill = backfill;
    }

    static String pathFor(Long videoId) {
        return "thumbnails/video-" + videoId + ".jpg";
    }

    @Async("thumbnailExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onUploaded(VideoUploaded event) {
        generate(event.videoId());
    }

    /** Covers videos uploaded before thumbnails existed, or while FFmpeg was unavailable. */
    @Async("thumbnailExecutor")
    @EventListener(ApplicationReadyEvent.class)
    public void generateMissing() {
        if (backfill) {
            videos.findByThumbnailPathIsNull().forEach(v -> generate(v.getId()));
        }
    }

    public void generate(Long videoId) {
        Video video = videos.findById(videoId).orElse(null);
        if (video == null) {
            return;
        }
        Path source = storage.resolve(video.getStoragePath());
        if (!Files.isRegularFile(source)) {
            return;
        }
        String relative = pathFor(videoId);
        try {
            Long duration = duration(source);
            Path target = storage.prepare(relative);
            double position = duration == null ? 0 : duration * 0.1;
            tools.ffmpeg(TIMEOUT, List.of("-protocol_whitelist", "file",
                    "-ss", String.format(Locale.ROOT, "%.2f", position), "-i", source.toString(),
                    "-frames:v", "1", "-vf", "scale=480:-2", target.toString()));
            if (!Files.isRegularFile(target)) {
                throw new IOException("FFmpeg produced no picture");
            }
            if (videos.setMediaInfo(videoId, relative, duration) == 0) {
                storage.delete(relative); // the video was deleted meanwhile
            }
        } catch (IOException e) {
            log.warn("No thumbnail for video {}: {}", videoId, e.getMessage());
            storage.delete(relative);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Length in seconds, or null when the file does not record it. */
    private Long duration(Path source) throws IOException, InterruptedException {
        String output = tools.ffprobe(List.of("-protocol_whitelist", "file",
                "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", source.toString()));
        try {
            return Math.round(Double.parseDouble(output.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
