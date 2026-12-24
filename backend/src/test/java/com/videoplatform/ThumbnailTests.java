package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.service.ThumbnailService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Needs FFmpeg to be installed. */
@SpringBootTest(properties = {"app.storage.root=target/test-storage", "app.upload.min-free-space=1MB"})
@AutoConfigureMockMvc
@Transactional
class ThumbnailTests {

    @Autowired MockMvc mvc;
    @Autowired ThumbnailService thumbnails;
    @Value("${app.ffmpeg.path}") String ffmpeg;

    @Test
    void makesAPictureAndReadsTheLength(@TempDir Path folder) throws Exception {
        Path source = folder.resolve("test.mp4");
        Process process = new ProcessBuilder(ffmpeg, "-v", "error", "-f", "lavfi",
                "-i", "testsrc=duration=3:size=320x240:rate=10", "-pix_fmt", "yuv420p", source.toString())
                .inheritIO().start();
        assertThat(process.waitFor()).isZero();

        String token = register();
        Long id = upload(token, Files.readAllBytes(source));
        thumbnails.generate(id);

        String response = mvc.perform(get("/api/videos/" + id))
                .andExpect(jsonPath("$.durationSeconds").value(3))
                .andReturn().getResponse().getContentAsString();
        String url = JsonPath.read(response, "$.thumbnailUrl");
        byte[] picture = mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(picture).startsWith((byte) 0xFF, (byte) 0xD8);
    }

    @Test
    void aBrokenVideoJustHasNoPicture() throws Exception {
        Long id = upload(register(), "\0\0\0\u0018ftypisom-broken".getBytes(StandardCharsets.ISO_8859_1));

        thumbnails.generate(id);

        mvc.perform(get("/api/videos/" + id)).andExpect(jsonPath("$.thumbnailUrl").isEmpty());
        mvc.perform(get("/api/videos/" + id + "/thumbnail")).andExpect(status().isNotFound());
    }

    private String register() throws Exception {
        String body = "{\"name\":\"T\",\"email\":\"%s@example.invalid\",\"password\":\"password123\"}"
                .formatted(UUID.randomUUID());
        return "Bearer " + JsonPath.<String>read(mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    private Long upload(String token, byte[] content) throws Exception {
        String response = mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", content))
                        .param("title", "Thumb").header("Authorization", token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }
}
