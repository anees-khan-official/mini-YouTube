package com.videoplatform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.repository.VideoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VideoRepository videos;

    @Test
    void registerAndLogin() throws Exception {
        register("api-a@example.invalid");
        mvc.perform(json("/api/auth/register", body("api-a@example.invalid", "password123")))
                .andExpect(status().isConflict());
        mvc.perform(json("/api/auth/login", body("API-A@example.invalid", "password123")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
        mvc.perform(json("/api/auth/login", body("api-a@example.invalid", "wrong-password")))
                .andExpect(status().isUnauthorized());
        mvc.perform(json("/api/auth/register", body("not-an-email", "short")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void onlyTheOwnerCanSeeEditAndDeleteAnUnfinishedVideo() throws Exception {
        String owner = register("api-owner@example.invalid");
        String other = register("api-other@example.invalid");
        Long id = createVideo("api-owner@example.invalid").getId();
        String edit = "{\"title\":\"100% new_title\"}";

        mvc.perform(get("/api/videos/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/videos/" + id).header("Authorization", other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/videos/" + id).header("Authorization", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.storagePath").doesNotExist());
        mvc.perform(get("/api/videos/my-videos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/videos/my-videos").header("Authorization", owner))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(delete("/api/videos/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/videos/" + id).header("Authorization", other))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/videos/" + id).header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("100% new_title"));

        videos.findById(id).orElseThrow().setStreamingStatus(StreamingStatus.AVAILABLE);
        videos.flush();
        mvc.perform(get("/api/videos/search").param("query", "100% NEW_"))
                .andExpect(jsonPath("$.items[0].id").value(id.intValue()));
        mvc.perform(delete("/api/videos/" + id).header("Authorization", owner))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/videos/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void everyPlayIsCounted() throws Exception {
        String owner = register("api-views@example.invalid");
        Long id = createVideo("api-views@example.invalid").getId();
        String url = "/api/videos/" + id + "/views";

        // not ready: hidden from guests, and the owner's preview is not counted
        mvc.perform(post(url)).andExpect(status().isNotFound());
        mvc.perform(post(url).header("Authorization", owner)).andExpect(jsonPath("$.views").value(0));

        videos.findById(id).orElseThrow().setStreamingStatus(StreamingStatus.AVAILABLE);
        videos.flush();
        mvc.perform(post(url)).andExpect(jsonPath("$.views").value(1));
        mvc.perform(post(url)).andExpect(jsonPath("$.views").value(2));
        // the uploader's own account is counted once; its replays are not views
        mvc.perform(post(url).header("Authorization", owner)).andExpect(jsonPath("$.views").value(3));
        mvc.perform(post(url).header("Authorization", owner)).andExpect(jsonPath("$.views").value(3));
        mvc.perform(post(url).header("Authorization", owner)).andExpect(jsonPath("$.views").value(3));
        // everybody else is still counted every time
        mvc.perform(post(url)).andExpect(jsonPath("$.views").value(4));
        String other = register("api-views-fan@example.invalid");
        mvc.perform(post(url).header("Authorization", other)).andExpect(jsonPath("$.views").value(5));
        mvc.perform(post(url).header("Authorization", other)).andExpect(jsonPath("$.views").value(6));
        mvc.perform(get("/api/videos/" + id)).andExpect(jsonPath("$.views").value(6));
    }

    @Test
    void swaggerDescriptionIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    private Video createVideo(String ownerEmail) {
        Video video = new Video();
        video.setTitle("Draft");
        video.setOriginalFilename("a.mp4");
        video.setStoredFilename("api-test.mp4");
        video.setStoragePath("originals/api-test.mp4");
        video.setMimeType("video/mp4");
        video.setFileSize(1L);
        video.setUploadedBy(users.findByEmailIgnoreCase(ownerEmail).orElseThrow());
        return videos.saveAndFlush(video);
    }

    private String register(String email) throws Exception {
        String response = mvc.perform(json("/api/auth/register", body(email, "password123")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }

    private static String body(String email, String password) {
        return "{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
