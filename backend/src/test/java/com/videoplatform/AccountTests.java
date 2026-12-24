package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.repository.VideoRepository;
import jakarta.persistence.EntityManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** The settings of an account. */
@SpringBootTest(properties = "app.storage.root=target/test-storage")
@AutoConfigureMockMvc
@Transactional
class AccountTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired EntityManager entities;

    @Test
    void theChannelNameAndDescriptionCanBeChanged() throws Exception {
        String token = register("set-name@example.invalid");
        Video video = createVideo("set-name@example.invalid");
        Long id = video.getUploadedBy().getId();

        mvc.perform(json(put("/api/me/profile"), "{\"name\":\"  \"}", token)).andExpect(status().isBadRequest());
        mvc.perform(json(put("/api/me/profile"), "{\"name\":\" My Channel \",\"about\":\"Cooking\"}", token))
                .andExpect(jsonPath("$.name").value("My Channel")).andExpect(jsonPath("$.about").value("Cooking"));
        mvc.perform(get("/api/users/" + id)).andExpect(jsonPath("$.name").value("My Channel"))
                .andExpect(jsonPath("$.about").value("Cooking"));
        mvc.perform(get("/api/videos/" + video.getId()))
                .andExpect(jsonPath("$.uploaderName").value("My Channel"));
    }

    @Test
    void aPhotoIsStoredAsASmallJpegAndOtherFilesAreRefused() throws Exception {
        String token = register("set-photo@example.invalid");
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(600, 400, BufferedImage.TYPE_INT_ARGB), "png", png);

        mvc.perform(photo("not a picture".getBytes(), token)).andExpect(status().isUnsupportedMediaType());
        String response = mvc.perform(photo(png.toByteArray(), token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String url = JsonPath.read(response, "$.avatarUrl");

        byte[] stored = mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(ImageIO.read(new ByteArrayInputStream(stored)).getWidth()).isEqualTo(256);

        mvc.perform(as(delete("/api/me/avatar"), token)).andExpect(jsonPath("$.avatarUrl").isEmpty());
        mvc.perform(get(url)).andExpect(status().isNotFound());
    }

    @Test
    void emailChangeNeedsThePasswordAndAFreeAddress() throws Exception {
        String token = register("set-mail@example.invalid");
        register("set-taken@example.invalid");

        mvc.perform(json(put("/api/me/email"), email("set-new@example.invalid", "wrong-password"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(json(put("/api/me/email"), email("SET-TAKEN@example.invalid", "password123"), token))
                .andExpect(status().isConflict());
        mvc.perform(json(put("/api/me/email"), email("set-new@example.invalid", "password123"), token))
                .andExpect(jsonPath("$.email").value("set-new@example.invalid"));
        login("set-new@example.invalid", "password123", 200);
        login("set-mail@example.invalid", "password123", 401);
    }

    @Test
    void aNewPasswordSignsOutOtherDevices() throws Exception {
        String old = register("set-pass@example.invalid");
        String change = "{\"currentPassword\":\"password123\",\"newPassword\":\"another-password\"}";

        mvc.perform(json(put("/api/me/password"), change.replace("password123", "wrong-password"), old))
                .andExpect(status().isBadRequest());
        String response = mvc.perform(json(put("/api/me/password"), change, old)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String fresh = "Bearer " + JsonPath.<String>read(response, "$.token");

        mvc.perform(as(get("/api/auth/me"), old)).andExpect(status().isUnauthorized());
        mvc.perform(as(get("/api/auth/me"), fresh)).andExpect(status().isOk());
        login("set-pass@example.invalid", "another-password", 200);
        login("set-pass@example.invalid", "password123", 401);

        mvc.perform(as(post("/api/me/sign-out-others"), fresh)).andExpect(status().isOk());
        mvc.perform(as(get("/api/auth/me"), fresh)).andExpect(status().isUnauthorized());
    }

    @Test
    void aPausedHistoryStillCountsViews() throws Exception {
        String token = register("set-history@example.invalid");
        Long video = createVideo("set-history@example.invalid").getId();

        mvc.perform(json(put("/api/me/preferences"), "{\"saveHistory\":false}", token))
                .andExpect(jsonPath("$.saveHistory").value(false));
        mvc.perform(as(post("/api/videos/" + video + "/views"), token)).andExpect(jsonPath("$.views").value(1));
        mvc.perform(as(get("/api/me/history"), token)).andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void deletingTheAccountRemovesItsVideos() throws Exception {
        String token = register("set-delete@example.invalid");
        Video video = createVideo("set-delete@example.invalid");
        Long owner = video.getUploadedBy().getId();
        register("set-other@example.invalid");
        Long kept = createVideo("set-other@example.invalid").getId();
        mvc.perform(as(post("/api/videos/" + video.getId() + "/views"), token)).andExpect(status().isOk());
        mvc.perform(as(post("/api/videos/" + kept + "/views"), token)).andExpect(status().isOk());
        // as in the running application, the delete starts with nothing loaded
        entities.flush();
        entities.clear();

        mvc.perform(json(post("/api/me/delete"), "{\"password\":\"wrong-password\"}", token))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/me/delete"), "{\"password\":\"password123\"}", token))
                .andExpect(status().isNoContent());
        videos.flush();

        mvc.perform(get("/api/videos/" + video.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/api/users/" + owner)).andExpect(status().isNotFound());
        mvc.perform(as(get("/api/auth/me"), token)).andExpect(status().isUnauthorized());
        login("set-delete@example.invalid", "password123", 401);
        // what they watched elsewhere stays counted
        mvc.perform(get("/api/videos/" + kept)).andExpect(jsonPath("$.views").value(1));
    }

    private Video createVideo(String ownerEmail) {
        Video video = new Video();
        video.setTitle("Settings");
        video.setOriginalFilename("a.mp4");
        video.setStoredFilename("set-" + UUID.randomUUID() + ".mp4");
        video.setStoragePath("originals/" + video.getStoredFilename());
        video.setMimeType("video/mp4");
        video.setFileSize(1L);
        video.setStreamingStatus(StreamingStatus.AVAILABLE);
        video.setUploadedBy(users.findByEmailIgnoreCase(ownerEmail).orElseThrow());
        return videos.saveAndFlush(video);
    }

    private String register(String email) throws Exception {
        String body = "{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email);
        String response = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }

    private void login(String email, String password, int expected) throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(email(email, password)))
                .andExpect(status().is(expected));
    }

    private static String email(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body,
            String token) {
        return as(request.contentType(MediaType.APPLICATION_JSON).content(body), token);
    }

    private static RequestBuilder photo(byte[] bytes, String token) {
        return multipart(HttpMethod.PUT, "/api/me/avatar")
                .file(new MockMultipartFile("file", "photo.png", "image/png", bytes))
                .header(HttpHeaders.AUTHORIZATION, token);
    }
}
