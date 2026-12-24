package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.videoplatform.entity.*;
import com.videoplatform.repository.*;
import jakarta.persistence.EntityManager;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

/** Runs against the configured database; every test is rolled back. */
@SpringBootTest
@Transactional
class DatabaseTests {

    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired VideoStreamRepository streams;
    @Autowired VideoViewRepository views;
    @Autowired EntityManager em;

    @Test
    void savesSearchesAndCascadesDelete() {
        User user = users.save(newUser("db-test@example.invalid"));

        Video video = new Video();
        video.setTitle("Database Test Video");
        video.setOriginalFilename("a.mp4");
        video.setStoredFilename("db-test.mp4");
        video.setStoragePath("originals/db-test.mp4");
        video.setMimeType("video/mp4");
        video.setFileSize(10L);
        video.setUploadedBy(user);
        video.setStreamingStatus(StreamingStatus.AVAILABLE);
        videos.save(video);

        VideoStream stream = new VideoStream();
        stream.setVideo(video);
        stream.setResolution("360p");
        stream.setPlaylistPath("processed/x/360p/playlist.m3u8");
        stream.setBitrate(800_000L);
        streams.save(stream);

        VideoView view = new VideoView();
        view.setVideo(video);
        views.save(view);
        em.flush();
        em.clear();

        var found = videos.find(StreamingStatus.AVAILABLE, EnumSet.allOf(Category.class), 0, Long.MAX_VALUE,
                "%test vid%", PageRequest.of(0, 10));
        assertThat(found.getContent()).extracting(Video::getStoredFilename).contains("db-test.mp4");

        videos.deleteById(video.getId());
        em.flush();
        em.clear();
        assertThat(streams.findByVideoIdOrderByBitrate(video.getId())).isEmpty();
        assertThat(views.countByVideoId(video.getId())).isZero();
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() {
        users.saveAndFlush(newUser("same@example.invalid"));
        assertThatThrownBy(() -> users.saveAndFlush(newUser("SAME@example.invalid")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User newUser(String email) {
        User user = new User();
        user.setName("Test");
        user.setEmail(email);
        user.setPasswordHash("not-a-real-hash");
        return user;
    }
}
