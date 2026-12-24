package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.repository.VideoRepository;
import com.videoplatform.repository.VideoViewRepository;
import com.videoplatform.security.CaptchaService;
import com.videoplatform.service.StorageService;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Captcha and rate limits are on here. Every test uses its own address so counts do not mix. */
@SpringBootTest(properties = {"app.captcha.enabled=true", "app.rate-limit.enabled=true",
        "app.storage.root=target/test-storage"})
@AutoConfigureMockMvc
@Transactional
class SecurityTests {

    @Autowired MockMvc mvc;
    @Autowired CaptchaService captchas;
    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired VideoViewRepository views;
    @Autowired StorageService storage;

    @Test
    void captchaIsAPictureThatWorksOnce() throws Exception {
        var response = mvc.perform(get("/api/auth/captcha").with(from("10.0.0.1")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().exists("X-Captcha-Id"))
                .andReturn().getResponse();
        assertThat(ImageIO.read(new ByteArrayInputStream(response.getContentAsByteArray())).getWidth())
                .isEqualTo(180);

        var challenge = captchas.issue();
        register("10.0.0.1", challenge.id(), challenge.code()).andExpect(status().isCreated());
        // the same code cannot be used again
        register("10.0.0.1", challenge.id(), challenge.code()).andExpect(status().isBadRequest());
    }

    @Test
    void registerAndLoginNeedTheRightCode() throws Exception {
        var challenge = captchas.issue();
        String wrong = challenge.code().equals("00000") ? "11111" : "00000";
        register("10.0.0.2", challenge.id(), wrong).andExpect(status().isBadRequest());
        register("10.0.0.2", challenge.id(), challenge.code()).andExpect(status().isBadRequest());
        register("10.0.0.2", null, null).andExpect(status().isBadRequest());
        login("10.0.0.2", "nobody@example.invalid", "password123", null)
                .andExpect(status().isBadRequest());
    }

    @Test
    void repeatedWrongPasswordsLockThatAddressOnly() throws Exception {
        String email = createAccount("10.0.0.3");
        for (int i = 0; i < 5; i++) {
            login("10.0.0.3", email, "wrong-password", captchas.issue())
                    .andExpect(status().isUnauthorized());
        }
        login("10.0.0.3", email, "password123", captchas.issue())
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        // the real owner elsewhere is not locked out
        login("10.0.0.4", email, "password123", captchas.issue()).andExpect(status().isOk());
    }

    @Test
    void tooManyRequestsAreRefused() throws Exception {
        for (int i = 0; i < 10; i++) {
            login("10.0.0.5", "a" + i + "@example.invalid", "x", null).andExpect(status().isBadRequest());
        }
        login("10.0.0.5", "a@example.invalid", "x", null)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("Too many")));
    }

    @Test
    void uploadsAreLimitedPerAccount() throws Exception {
        String token = token("10.0.0.6");
        String empty = "{\"filename\":\"a.txt\",\"title\":\"t\",\"totalSize\":10}";
        for (int i = 0; i < 30; i++) {
            mvc.perform(post("/api/videos/upload/sessions").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(empty))
                    .andExpect(status().isUnsupportedMediaType());
        }
        mvc.perform(post("/api/videos/upload/sessions").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(empty))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void otherWebsitesGetNoCrossOriginPermission() throws Exception {
        mvc.perform(get("/api/videos").header("Origin", "https://evil.example"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mvc.perform(options("/api/videos/1").header("Origin", "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void largeJsonAndPathsOutsideTheMediaFolderAreRefused() throws Exception {
        String huge = "{\"email\":\"" + "a".repeat(70_000) + "\"}";
        mvc.perform(post("/api/auth/login").with(from("10.0.0.7"))
                        .contentType(MediaType.APPLICATION_JSON).content(huge))
                .andExpect(status().is(413));
        assertThatThrownBy(() -> storage.resolve("../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.resolve("originals/../../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void watchedTimeNeedsTheKeyFromTheViewAndOnlyGrows() throws Exception {
        String email = createAccount("10.0.0.8");
        Video video = new Video();
        video.setTitle("Watched");
        video.setOriginalFilename("a.mp4");
        video.setStoredFilename("watched-test.mp4");
        video.setStoragePath("originals/watched-test.mp4");
        video.setMimeType("video/mp4");
        video.setFileSize(1L);
        video.setDurationSeconds(60L);
        video.setStreamingStatus(StreamingStatus.AVAILABLE);
        video.setUploadedBy(users.findByEmailIgnoreCase(email).orElseThrow());
        Long id = videos.saveAndFlush(video).getId();
        // HEAD is allowed like GET: 404 because there is no file, not 401
        mvc.perform(head("/api/videos/" + id + "/stream")).andExpect(status().isNotFound());

        String counted = mvc.perform(post("/api/videos/" + id + "/views").with(from("10.0.0.8")))
                .andReturn().getResponse().getContentAsString();
        int viewId = JsonPath.read(counted, "$.viewId");
        String url = "/api/videos/" + id + "/views/" + viewId;

        report(url, 20, "not-the-key").andExpect(status().isNotFound());
        String key = JsonPath.read(counted, "$.key");
        report(url, 20, key).andExpect(status().isNoContent());
        report(url, 5, key).andExpect(status().isNoContent());
        assertThat(views.findById((long) viewId).orElseThrow().getWatchedDuration()).isEqualTo(20);
        report(url, 5000, key).andExpect(status().isNoContent());
        assertThat(views.findById((long) viewId).orElseThrow().getWatchedDuration()).isEqualTo(60);
    }

    private ResultActions report(String url, long seconds, String key) throws Exception {
        return mvc.perform(post(url).with(from("10.0.0.8")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"seconds\":%d,\"key\":\"%s\"}".formatted(seconds, key)));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private ResultActions register(String address, String captchaId, String answer) throws Exception {
        String body = "{\"name\":\"Sec\",\"email\":\"%s@example.invalid\",\"password\":\"password123\""
                .formatted(UUID.randomUUID()) + captcha(captchaId, answer) + "}";
        return mvc.perform(post("/api/auth/register").with(from(address))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions login(String address, String email, String password,
            CaptchaService.Challenge challenge) throws Exception {
        String body = "{\"email\":\"%s\",\"password\":\"%s\"".formatted(email, password)
                + (challenge == null ? "" : captcha(challenge.id(), challenge.code())) + "}";
        return mvc.perform(post("/api/auth/login").with(from(address))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String captcha(String id, String answer) {
        return id == null ? "" : ",\"captchaId\":\"%s\",\"captchaAnswer\":\"%s\"".formatted(id, answer);
    }

    private String createAccount(String address) throws Exception {
        var challenge = captchas.issue();
        String response = register(address, challenge.id(), challenge.code())
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.user.email");
    }

    private String token(String address) throws Exception {
        var challenge = captchas.issue();
        String response = register(address, challenge.id(), challenge.code())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }
}
