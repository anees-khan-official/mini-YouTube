package com.videoplatform.service;

import com.videoplatform.entity.*;
import com.videoplatform.repository.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Converts a video into HLS renditions for adaptive streaming.
 * PENDING, then PROCESSING, then READY or FAILED.
 */
@Service
public class VideoProcessingService {

    private static final Logger log = LoggerFactory.getLogger(VideoProcessingService.class);
    private static final int ATTEMPTS = 2;
    private static final int SEGMENT_SECONDS = 6;
    private static final Pattern SIZE = Pattern.compile("(\\d+)x(\\d+)");

    /** height is the shorter side, so portrait videos are treated like landscape ones. */
    private record Quality(int height, int videoKbps, int audioKbps) {
    }

    private static final List<Quality> QUALITIES = List.of(
            new Quality(360, 800, 96), new Quality(480, 1400, 128), new Quality(720, 2800, 128));

    private record Rendition(String name, int width, int height, long bandwidth) {
    }

    private final VideoRepository videos;
    private final VideoStreamRepository streams;
    private final StorageService storage;
    private final MediaTools tools;
    private final TaskExecutor executor;
    private final TransactionTemplate transaction;
    private final Duration timeout;
    private final boolean backfill;
    private final Set<Long> running = ConcurrentHashMap.newKeySet();

    VideoProcessingService(VideoRepository videos, VideoStreamRepository streams, StorageService storage,
            MediaTools tools, @Qualifier("processingExecutor") TaskExecutor executor,
            TransactionTemplate transaction,
            @Value("${app.processing.timeout}") Duration timeout,
            @Value("${app.media.backfill}") boolean backfill) {
        this.videos = videos;
        this.streams = streams;
        this.storage = storage;
        this.tools = tools;
        this.executor = executor;
        this.transaction = transaction;
        this.timeout = timeout;
        this.backfill = backfill;
    }

    static String folderFor(Long videoId) {
        return "processed/video-" + videoId;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onUploaded(VideoUploaded event) {
        executor.execute(() -> process(event.videoId()));
    }

    /** A restart can leave videos waiting or half done. */
    @EventListener(ApplicationReadyEvent.class)
    public void resume() {
        if (backfill) {
            videos.findByProcessingStatusIn(List.of(ProcessingStatus.PENDING, ProcessingStatus.PROCESSING))
                    .forEach(v -> executor.execute(() -> process(v.getId())));
        }
    }

    public void process(Long videoId) {
        if (!running.add(videoId)) {
            return;
        }
        String temporary = folderFor(videoId) + ".tmp";
        try {
            Video video = videos.findById(videoId).orElse(null);
            if (video == null) {
                return;
            }
            StreamingStatus availability = video.getStreamingStatus();
            String original = video.getStoragePath();
            videos.setStatus(videoId, ProcessingStatus.PROCESSING, availability, null);

            for (int attempt = 1; ; attempt++) {
                try {
                    storage.delete(temporary); // partial output of an earlier attempt
                    List<Rendition> renditions = convert(video, temporary);
                    publish(videoId, original, temporary, renditions);
                    log.info("Video {} processed: {}", videoId, renditions.stream().map(Rendition::name).toList());
                    return;
                } catch (IOException e) {
                    MediaException media = e instanceof MediaException m ? m
                            : new MediaException("Processing failed on the server", true, e.toString());
                    log.warn("Processing video {} failed (attempt {}): {}", videoId, attempt, media.getMessage());
                    if (!media.isRetryable() || attempt == ATTEMPTS) {
                        fail(videoId, availability, media.getUserMessage());
                        return;
                    }
                }
            }
        } catch (InterruptedException e) {
            // Shutting down: the status stays PROCESSING and resume() picks it up
            Thread.currentThread().interrupt();
        } catch (InvalidVideo e) {
            log.warn("Video {} is not playable: {}", videoId, e.getMessage());
            // A file that is not really a video must not stay in the public list
            fail(videoId, StreamingStatus.UNAVAILABLE, "The file could not be read as a video");
        } catch (RuntimeException e) {
            log.error("Processing video {} failed", videoId, e);
            videos.findById(videoId).ifPresent(v ->
                    fail(videoId, v.getStreamingStatus(), "Processing failed on the server"));
        } finally {
            storage.delete(temporary);
            running.remove(videoId);
        }
    }

    private static class InvalidVideo extends RuntimeException {
        InvalidVideo(String message) {
            super(message);
        }
    }

    private List<Rendition> convert(Video video, String temporary) throws IOException, InterruptedException {
        Path source = storage.resolve(video.getStoragePath());
        if (!Files.isRegularFile(source)) {
            throw new MediaException("The uploaded file is missing", false, "no file " + video.getStoragePath());
        }
        int[] size = readSize(source);
        if (storage.usableSpace() < video.getFileSize() * 2) {
            throw new MediaException("Not enough disk space on the server", false, "disk space");
        }
        int shortSide = Math.min(size[0], size[1]);

        // Never enlarge a video; a very small one gets a single rendition at its own size
        List<Quality> wanted = new ArrayList<>(QUALITIES.stream().filter(q -> q.height() <= shortSide).toList());
        if (wanted.isEmpty()) {
            wanted.add(new Quality(Math.max(shortSide / 2 * 2, 2), 600, 96));
        }

        List<Rendition> renditions = new ArrayList<>();
        StringBuilder master = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n");
        for (Quality quality : wanted) {
            Rendition rendition = encode(source, temporary, quality);
            renditions.add(rendition);
            master.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(rendition.bandwidth())
                    .append(",RESOLUTION=").append(rendition.width()).append('x').append(rendition.height())
                    .append('\n').append(rendition.name()).append("/playlist.m3u8\n");
        }
        Files.writeString(storage.prepare(temporary + "/master.m3u8"), master);
        return renditions;
    }

    /** Width and height of the first video stream. */
    private int[] readSize(Path file) throws IOException, InterruptedException {
        String output;
        try {
            output = tools.ffprobe(List.of("-protocol_whitelist", "file", "-select_streams", "v:0",
                    "-show_entries", "stream=width,height", "-of", "csv=p=0:s=x", file.toString()));
        } catch (MediaException e) {
            if (e.getMessage().startsWith("exit")) {
                throw new InvalidVideo(e.getMessage());
            }
            throw e; // FFprobe itself could not run
        }
        Matcher m = SIZE.matcher(output);
        if (!m.find()) {
            throw new InvalidVideo("no video stream");
        }
        return new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))};
    }

    private Rendition encode(Path source, String temporary, Quality quality)
            throws IOException, InterruptedException {
        String name = quality.height() + "p";
        Path playlist = storage.prepare(temporary + "/" + name + "/playlist.m3u8");
        int h = quality.height();
        int maxRate = quality.videoKbps() * 107 / 100;

        tools.ffmpeg(timeout, List.of(
                "-protocol_whitelist", "file", "-i", source.toString(),
                "-map", "0:v:0", "-map", "0:a:0?",
                // the shorter side becomes h, whichever way up the video is
                "-vf", "scale='if(gt(iw,ih),-2," + h + ")':'if(gt(iw,ih)," + h + ",-2)'",
                "-c:v", "libx264", "-preset", "veryfast", "-profile:v", "main", "-pix_fmt", "yuv420p",
                "-b:v", quality.videoKbps() + "k", "-maxrate", maxRate + "k",
                "-bufsize", quality.videoKbps() * 3 / 2 + "k",
                // key frames at the same moments in every rendition, so the player can switch
                "-force_key_frames", "expr:gte(t,n_forced*" + SEGMENT_SECONDS + ")", "-sc_threshold", "0",
                "-c:a", "aac", "-b:a", quality.audioKbps() + "k", "-ac", "2", "-ar", "48000",
                "-f", "hls", "-hls_time", String.valueOf(SEGMENT_SECONDS), "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", playlist.resolveSibling("segment_%03d.ts").toString(),
                playlist.toString()));

        int[] size = readSize(validate(playlist));
        return new Rendition(name, size[0], size[1], (maxRate + quality.audioKbps()) * 1000L);
    }

    /** Checks the playlist is complete and every segment exists. Returns the first segment. */
    private Path validate(Path playlist) throws IOException {
        List<String> lines = Files.readAllLines(playlist);
        List<Path> segments = lines.stream()
                .filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(playlist::resolveSibling)
                .toList();
        if (!lines.contains("#EXT-X-ENDLIST") || segments.isEmpty()) {
            throw new MediaException("The video could not be converted", true, "incomplete playlist");
        }
        for (Path segment : segments) {
            if (!Files.isRegularFile(segment) || Files.size(segment) == 0) {
                throw new MediaException("The video could not be converted", true,
                        "missing segment " + segment.getFileName());
            }
        }
        return segments.getFirst();
    }

    /** Moves the finished output into place and records it. */
    private void publish(Long videoId, String original, String temporary, List<Rendition> renditions)
            throws IOException {
        String folder = folderFor(videoId);
        storage.delete(folder);
        Files.move(storage.resolve(temporary), storage.resolve(folder), StandardCopyOption.ATOMIC_MOVE);

        boolean saved = Boolean.TRUE.equals(transaction.execute(tx -> {
            streams.deleteAllForVideo(videoId);
            if (videos.setStatus(videoId, ProcessingStatus.READY, StreamingStatus.AVAILABLE, null) == 0) {
                return false;
            }
            Video video = videos.getReferenceById(videoId);
            for (Rendition rendition : renditions) {
                VideoStream stream = new VideoStream();
                stream.setVideo(video);
                stream.setResolution(rendition.name());
                stream.setPlaylistPath(folder + "/" + rendition.name() + "/playlist.m3u8");
                stream.setBitrate(rendition.bandwidth());
                streams.save(stream);
            }
            return true;
        }));
        if (!saved) { // deleted while it was being converted
            storage.delete(folder);
            storage.delete(original);
        }
    }

    private void fail(Long videoId, StreamingStatus availability, String message) {
        videos.setStatus(videoId, ProcessingStatus.FAILED, availability, message);
    }
}
