package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.repository.VideoStreamRepository;
import com.videoplatform.service.VideoProcessingService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
@SpringBootTest(properties = {"app.storage.root=target/test-storage", "app.upload.min-free-space=1MB",
        "app.upload.max-size=50MB"})
@AutoConfigureMockMvc
@Transactional
class ProcessingTests {

    @Autowired MockMvc mvc;
    @Autowired VideoProcessingService processing;
    @Autowired VideoStreamRepository streams;
    @Value("${app.ffmpeg.path}") String ffmpeg;
    @TempDir Path folder;

    String token;

    @BeforeEach
    void register() throws Exception {
        String body = "{\"name\":\"P\",\"email\":\"%s@example.invalid\",\"password\":\"password123\"}"
                .formatted(UUID.randomUUID());
        token = "Bearer " + JsonPath.<String>read(mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    @Test
    void makesThreeQualitiesAndServesThem() throws Exception {
        Long id = upload("big.mp4", video("big.mp4", "1280x720", 8));
        mvc.perform(get("/api/videos/" + id))
                .andExpect(jsonPath("$.processingStatus").value("PENDING"))
                .andExpect(jsonPath("$.hlsUrl").isEmpty());
        mvc.perform(get("/api/videos/" + id + "/playlist.m3u8")).andExpect(status().isNotFound());

        processing.process(id);

        mvc.perform(get("/api/videos/" + id))
                .andExpect(jsonPath("$.processingStatus").value("READY"))
                .andExpect(jsonPath("$.hlsUrl").value("/api/videos/" + id + "/playlist.m3u8"));
        assertThat(streams.findByVideoIdOrderByBitrate(id)).extracting(s -> s.getResolution())
                .containsExactly("360p", "480p", "720p");
        assertThat(text("/api/videos/" + id + "/playlist.m3u8"))
                .contains("RESOLUTION=640x360", "RESOLUTION=1280x720", "480p/playlist.m3u8");
        assertThat(text("/api/videos/" + id + "/360p/playlist.m3u8"))
                .contains("segment_000.ts", "segment_001.ts", "#EXT-X-ENDLIST");
        mvc.perform(get("/api/videos/" + id + "/360p/segment_000.ts"))
                .andExpect(status().isOk()).andExpect(content().contentType("video/mp2t"));
        mvc.perform(get("/api/videos/" + id + "/360p/segment_999.ts")).andExpect(status().isNotFound());
        mvc.perform(get("/api/videos/" + id + "/360p/secret.txt")).andExpect(status().is4xxClientError());
        assertThat(Path.of("target/test-storage/processed/video-" + id + ".tmp")).doesNotExist();
    }

    @Test
    void convertsOtherFormatsAndKeepsPortraitVideoUpright() throws Exception {
        Long id = upload("phone.mkv", video("phone.mkv", "240x426", 2));
        mvc.perform(get("/api/videos/" + id)).andExpect(status().isNotFound());

        processing.process(id);

        mvc.perform(get("/api/videos/" + id)) // public once converted
                .andExpect(jsonPath("$.streamingStatus").value("AVAILABLE"));
        assertThat(text("/api/videos/" + id + "/playlist.m3u8"))
                .contains("RESOLUTION=240x426", "240p/playlist.m3u8");
    }

    @Test
    void recordsAFailureAndAllowsTryingAgain() throws Exception {
        Long id = upload("broken.mp4", "\0\0\0\u0018ftypisom-broken".getBytes(StandardCharsets.ISO_8859_1));
        mvc.perform(post("/api/videos/" + id + "/reprocess").header("Authorization", token))
                .andExpect(status().isConflict());

        processing.process(id);

        mvc.perform(get("/api/videos/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/videos/" + id).header("Authorization", token))
                .andExpect(jsonPath("$.processingStatus").value("FAILED"))
                .andExpect(jsonPath("$.processingError").value("The file could not be read as a video"));
        mvc.perform(post("/api/videos/" + id + "/reprocess").header("Authorization", token))
                .andExpect(jsonPath("$.processingStatus").value("PENDING"))
                .andExpect(jsonPath("$.processingError").isEmpty());
        assertThat(Path.of("target/test-storage/processed/video-" + id)).doesNotExist();
    }

    private byte[] video(String name, String size, int seconds) throws Exception {
        Path file = folder.resolve(name);
        List<String> command = new ArrayList<>(List.of(ffmpeg, "-v", "error",
                "-f", "lavfi", "-i", "testsrc=size=" + size + ":rate=15:duration=" + seconds,
                "-f", "lavfi", "-i", "sine=duration=" + seconds,
                "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p", "-c:a", "aac",
                "-shortest", file.toString()));
        assertThat(new ProcessBuilder(command).inheritIO().start().waitFor()).isZero();
        return Files.readAllBytes(file);
    }

    private Long upload(String name, byte[] content) throws Exception {
        String response = mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", name, "video/mp4", content))
                        .param("title", "Process").header("Authorization", token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private String text(String url) throws Exception {
        return mvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
