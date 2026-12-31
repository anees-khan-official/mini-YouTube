package com.videoplatform.service;

import com.videoplatform.dto.*;
import com.videoplatform.entity.*;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.*;
import com.videoplatform.security.MediaLinks;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class VideoService {

    private static final Logger log = LoggerFactory.getLogger(VideoService.class);
    private static final long MAX_THUMBNAIL_BYTES = 2 * 1024 * 1024;
    private static final int THUMBNAIL_SIDE = 960;

    private final VideoRepository videos;
    private final VideoViewRepository views;
    private final UserRepository users;
    private final StorageService storage;
    private final MediaLinks links;
    private final ApplicationEventPublisher events;

    /** A file that the caller is allowed to play. */
    public record Media(Path file, String mimeType) {
    }

    VideoService(VideoRepository videos, VideoViewRepository views, UserRepository users,
            StorageService storage, MediaLinks links, ApplicationEventPublisher events) {
        this.videos = videos;
        this.views = views;
        this.users = users;
        this.storage = storage;
        this.links = links;
        this.events = events;
    }

    /** category and length are null for all of them. */
    public PageResponse<VideoResponse> catalogue(Category category, VideoLength length, VideoSort sort,
            int page, int size) {
        return published("%", category, length, sort, page, size);
    }

    public PageResponse<VideoResponse> search(String query, Category category, VideoLength length,
            int page, int size) {
        return published(LikePattern.contains(query), category, length, VideoSort.LATEST, page, size);
    }

    private PageResponse<VideoResponse> published(String pattern, Category category, VideoLength length,
            VideoSort sort, int page, int size) {
        var categories = category == null ? EnumSet.allOf(Category.class) : EnumSet.of(category);
        long from = length == null ? 0 : length.from;
        long below = length == null ? Long.MAX_VALUE : length.below;
        Pageable pageable = pageable(page, size);
        return toPage(sort == VideoSort.TRENDING
                ? videos.findTrending(StreamingStatus.AVAILABLE, categories, from, below, pattern,
                        PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()))
                : videos.find(StreamingStatus.AVAILABLE, categories, from, below, pattern, pageable));
    }

    /** The given videos as list entries, in the order of the ids. */
    public List<VideoResponse> listed(List<Long> ids) {
        var found = videos.findByIdIn(ids).stream()
                .collect(Collectors.toMap(Video::getId, Function.identity()));
        return ids.stream().filter(found::containsKey).map(found::get).map(this::toResponse).toList();
    }

    /** The video, unless it cannot be played yet and belongs to someone else. */
    public Video visible(Long id, Long userId) {
        Video video = find(id);
        if (!isPublic(video) && !canManage(video, userId)) {
            throw notFound();
        }
        return video;
    }

    /** The public videos of one account. */
    public PageResponse<VideoResponse> channelVideos(Long userId, int page, int size) {
        return toPage(videos.findByUploadedByIdAndStreamingStatus(
                userId, StreamingStatus.AVAILABLE, pageable(page, size)));
    }

    public PageResponse<VideoResponse> myVideos(Long userId, int page, int size) {
        return toPage(videos.findByUploadedById(userId, pageable(page, size)));
    }

    /** Videos that cannot be played yet are visible only to their owner or an admin. */
    public VideoResponse details(Long id, Long userId) {
        Video video = visible(id, userId);
        VideoResponse response = toResponse(video).withStreamUrl(mediaUrl(video, "stream"));
        // Offered only once every rendition has been written and checked
        return video.getProcessingStatus() == ProcessingStatus.READY
                ? response.withHlsUrl(mediaUrl(video, "playlist.m3u8")) : response;
    }

    public Media media(Long id, Long userId, Long expires, String signature) {
        Video video = findPlayable(id, userId, expires, signature);
        return new Media(storage.resolve(video.getStoragePath()), video.getMimeType());
    }

    public Path thumbnail(Long id, Long userId, Long expires, String signature) {
        Video video = findPlayable(id, userId, expires, signature);
        String picture = pictureOf(video);
        if (picture == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No thumbnail yet");
        }
        return storage.resolve(picture);
    }

    /** The owner's own picture, or the one taken from the video. */
    private static String pictureOf(Video video) {
        return video.getCustomThumbnailPath() != null ? video.getCustomThumbnailPath() : video.getThumbnailPath();
    }

    /** The picture is drawn again as a JPEG, so nothing else that was in the file is kept. */
    @Transactional
    public VideoResponse setThumbnail(Long id, MultipartFile file, Long userId) {
        Video video = findManageable(id, userId);
        BufferedImage picture = Pictures.fit(Pictures.read(file, MAX_THUMBNAIL_BYTES), THUMBNAIL_SIDE);
        String path = "thumbnails/custom-" + UUID.randomUUID() + ".jpg";
        try {
            ImageIO.write(picture, "jpg", storage.prepare(path).toFile());
        } catch (IOException e) {
            log.error("Could not save a thumbnail", e);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the picture");
        }
        replaceThumbnail(video, path);
        return toResponse(videos.saveAndFlush(video));
    }

    /** Goes back to the picture taken from the video. */
    @Transactional
    public VideoResponse removeThumbnail(Long id, Long userId) {
        Video video = findManageable(id, userId);
        replaceThumbnail(video, null);
        return toResponse(videos.saveAndFlush(video));
    }

    /** The old file is removed only once the change has really been saved. */
    private void replaceThumbnail(Video video, String path) {
        String old = video.getCustomThumbnailPath();
        video.setCustomThumbnailPath(path);
        if (old != null) {
            afterCommit(() -> storage.delete(old));
        }
    }

    /** A file of the HLS output; playlists and segments are checked like the video itself. */
    public Path hlsFile(Long id, Long userId, Long expires, String signature, String name) {
        Video video = findPlayable(id, userId, expires, signature);
        if (video.getProcessingStatus() != ProcessingStatus.READY) {
            throw notFound();
        }
        return storage.resolve(VideoProcessingService.folderFor(id) + "/" + name);
    }

    /** Playable videos are public; others need the owner's login or a signed link. */
    private Video findPlayable(Long id, Long userId, Long expires, String signature) {
        Video video = find(id);
        if (!isPublic(video)
                && !links.isValid(id, expires, signature) && !canManage(video, userId)) {
            throw notFound();
        }
        return video;
    }

    private String mediaUrl(Video video, String kind) {
        String url = "/api/videos/" + video.getId() + "/" + kind;
        return isPublic(video) ? url : url + links.signedQuery(video.getId());
    }

    @Transactional
    public VideoResponse update(Long id, VideoUpdateRequest request, Long userId) {
        Video video = findManageable(id, userId);
        video.setTitle(request.title().trim());
        video.setDescription(request.description());
        if (request.category() != null) {
            video.setCategory(request.category());
        }
        return toResponse(videos.saveAndFlush(video));
    }

    @Transactional
    public void delete(Long id, Long userId) {
        remove(findManageable(id, userId));
    }

    /** Used when an account is deleted. */
    @Transactional
    public void deleteAllOf(Long userId) {
        videos.findByUploadedById(userId, Pageable.unpaged()).forEach(this::remove);
    }

    private void remove(Video video) {
        Long id = video.getId();
        String original = video.getStoragePath();
        String custom = video.getCustomThumbnailPath();
        videos.delete(video);
        // Remove files only once the database delete has really happened
        afterCommit(() -> {
            storage.delete(original);
            storage.delete(custom);
            storage.delete(ThumbnailService.pathFor(id));
            storage.delete(VideoProcessingService.folderFor(id));
        });
    }

    private static void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /** Upload/processing state, for the owner or an admin. */
    public UploadStatusResponse status(Long id, Long userId) {
        Video video = findManageable(id, userId);
        return new UploadStatusResponse(video.getId(), video.getProcessingStatus(), video.getStreamingStatus());
    }

    /**
     * Counts one play. userId is null for guests. Everybody else is counted on every play, but the
     * account that uploaded the video only once: its own replays are not views.
     */
    @Transactional
    public ViewCountResponse recordView(Long id, Long userId) {
        Video video = find(id);
        VideoView view = null;
        if (!isPublic(video)) {
            // Owners can open an unfinished video, which is not counted
            if (!canManage(video, userId)) {
                throw notFound();
            }
        } else if (!isRepeatByUploader(video, userId)) {
            view = new VideoView();
            view.setVideo(video);
            // not linked to the account while its history is paused
            if (userId != null) {
                users.findById(userId).filter(User::isSaveHistory).ifPresent(view::setUser);
            }
            views.save(view);
        }
        long total = views.countByVideoId(id);
        return view == null
                ? new ViewCountResponse(total, null, null)
                : new ViewCountResponse(total, view.getId(), links.viewKey(view.getId()));
    }

    /**
     * True when the uploader plays their own video again after one play was counted. A play is only
     * linked to the account while its history is on, so that is the only time a repeat can be
     * recognised; with the history paused every play is counted, as for any other viewer.
     */
    private boolean isRepeatByUploader(Video video, Long userId) {
        if (userId == null || video.getUploadedBy() == null || !userId.equals(video.getUploadedBy().getId())) {
            return false;
        }
        boolean linked = users.findById(userId).map(User::isSaveHistory).orElse(false);
        return linked && views.existsByVideoIdAndUserId(video.getId(), userId);
    }

    /** How many seconds of the video were played during one view. It only ever grows. */
    @Transactional
    public void recordWatched(Long id, Long viewId, WatchedRequest request) {
        VideoView view = links.isViewKey(viewId, request.key()) ? views.findById(viewId).orElse(null) : null;
        if (view == null || !view.getVideo().getId().equals(id)) {
            throw notFound();
        }
        Long length = view.getVideo().getDurationSeconds();
        long seconds = length == null ? request.seconds() : Math.min(request.seconds(), length);
        view.setWatchedDuration(Math.max(view.getWatchedDuration(), seconds));
    }

    /** Starts processing again after a failure. */
    @Transactional
    public VideoResponse reprocess(Long id, Long userId) {
        Video video = findManageable(id, userId);
        if (video.getProcessingStatus() != ProcessingStatus.FAILED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only a failed video can be processed again");
        }
        video.setProcessingStatus(ProcessingStatus.PENDING);
        video.setProcessingError(null);
        events.publishEvent(new VideoUploaded(id));
        return toResponse(videos.saveAndFlush(video));
    }

    private static boolean isPublic(Video video) {
        return video.getStreamingStatus() == StreamingStatus.AVAILABLE;
    }

    private Video find(Long id) {
        return videos.findById(id).orElseThrow(this::notFound);
    }

    private Video findManageable(Long id, Long userId) {
        Video video = find(id);
        if (!canManage(video, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only change your own videos");
        }
        return video;
    }

    private boolean canManage(Video video, Long userId) {
        if (userId == null) {
            return false;
        }
        // The role is read from the database so changes apply immediately
        return users.findById(userId)
                .map(u -> u.getRole() == Role.ADMIN || video.getUploadedBy().getId().equals(userId))
                .orElse(false);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Video not found");
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    private VideoResponse toResponse(Video video) {
        return VideoResponse.from(video, views.countByVideoId(video.getId()))
                .withThumbnailUrl(thumbnailUrl(video));
    }

    private String thumbnailUrl(Video video) {
        if (pictureOf(video) == null) {
            return null;
        }
        String url = mediaUrl(video, "thumbnail");
        String custom = video.getCustomThumbnailPath();
        if (custom == null) {
            return url;
        }
        // changes with every new picture, so a cached old one is not shown
        String version = custom.substring(custom.indexOf("custom-") + 7).substring(0, 8);
        return url + (url.contains("?") ? "&" : "?") + "v=" + version;
    }

    private PageResponse<VideoResponse> toPage(Page<Video> page) {
        return PageResponse.from(page.map(this::toResponse));
    }
}
