package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.repository.VideoRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Files go to a throw-away folder and database changes are rolled back. */
@SpringBootTest(properties = {"app.storage.root=target/test-storage", "app.upload.max-size=1MB",
        "app.upload.min-free-space=1MB"})
@AutoConfigureMockMvc
@Transactional
class UploadTests {

    @Autowired MockMvc mvc;
    @Autowired VideoRepository videos;

    String token;

    @BeforeEach
    void register() throws Exception {
        String body = "{\"name\":\"Up\",\"email\":\"%s@example.invalid\",\"password\":\"password123\"}"
                .formatted(UUID.randomUUID());
        String response = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        token = "Bearer " + JsonPath.<String>read(response, "$.token");
    }

    @Test
    void videosCanBeFilteredByCategory() throws Exception {
        String title = "cat" + UUID.randomUUID().toString().substring(0, 8);
        String response = mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", mp4(2000)))
                        .param("title", title).param("category", "TECH").header("Authorization", token))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.category").value("TECH"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(response, "$.id");

        mvc.perform(get("/api/videos").param("category", "TECH"))
                .andExpect(jsonPath("$.items[0].id").value(id));
        mvc.perform(get("/api/videos/search").param("query", title).param("category", "TECH"))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/api/videos/search").param("query", title).param("category", "PETS"))
                .andExpect(jsonPath("$.totalItems").value(0));

        mvc.perform(put("/api/videos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"category\":\"PETS\"}"))
                .andExpect(jsonPath("$.category").value("PETS"));
        // leaving it out keeps it
        mvc.perform(put("/api/videos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"" + title + "\"}"))
                .andExpect(jsonPath("$.category").value("PETS"));
        mvc.perform(get("/api/videos").param("category", "NOPE")).andExpect(status().isBadRequest());
    }

    @Test
    void videosUnderOneMinuteAreShorts() throws Exception {
        String word = "len" + UUID.randomUUID().toString().substring(0, 8);
        int under = uploadWithLength(word + " a", 59L);
        int minute = uploadWithLength(word + " b", 60L);
        int unknown = uploadWithLength(word + " c", null);

        mvc.perform(get("/api/videos/search").param("query", word).param("length", "SHORT"))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(under));
        mvc.perform(get("/api/videos/search").param("query", word).param("length", "LONG"))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[?(@.id == %d || @.id == %d)]".formatted(minute, unknown)).isNotEmpty());
        mvc.perform(get("/api/videos/search").param("query", word))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    private int uploadWithLength(String title, Long seconds) throws Exception {
        String response = mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", mp4(2000)))
                        .param("title", title).header("Authorization", token))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(response, "$.id");
        videos.findById((long) id).orElseThrow().setDurationSeconds(seconds);
        videos.flush();
        return id;
    }

    @Test
    void uploadsAVideoAndAllowsTheSameFileAgain() throws Exception {
        String response = upload("../../evil name.mp4", mp4(2000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.streamingStatus").value("AVAILABLE"))
                .andReturn().getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(response, "$.id")).longValue();

        var video = videos.findById(id).orElseThrow();
        assertThat(video.getOriginalFilename()).isEqualTo("evil name.mp4");
        assertThat(video.getStoragePath()).startsWith("originals/").doesNotContain("evil");
        assertThat(Files.size(Path.of("target/test-storage", video.getStoragePath()))).isEqualTo(2000);

        mvc.perform(get("/api/videos/upload/" + id + "/status").header("Authorization", token))
                .andExpect(jsonPath("$.processingStatus").value("PENDING"));
        mvc.perform(get("/api/videos/upload/" + id + "/status")).andExpect(status().isUnauthorized());
        String again = upload("../../evil name.mp4", mp4(2000)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long secondId = ((Number) JsonPath.read(again, "$.id")).longValue();
        assertThat(videos.findById(secondId).orElseThrow().getStoragePath())
                .isNotEqualTo(video.getStoragePath());
    }

    @Test
    void playableUploadsAreFoundByEveryoneByTitleAndAccountName() throws Exception {
        String unique = "zq" + UUID.randomUUID().toString().substring(0, 8);
        String body = "{\"name\":\"Channel %s\",\"email\":\"%s@example.invalid\",\"password\":\"password123\"}"
                .formatted(unique, unique);
        String account = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        token = "Bearer " + JsonPath.<String>read(account, "$.token");
        int userId = JsonPath.read(account, "$.user.id");
        mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", mp4(100)))
                        .param("title", "Public " + unique).header("Authorization", token))
                .andExpect(status().isCreated());
        // needs conversion first, so it stays private
        mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.flv", "video/x-flv", bytes("FLV\u0001")))
                        .param("title", "Hidden " + unique).header("Authorization", token))
                .andExpect(jsonPath("$.streamingStatus").value("UNAVAILABLE"));

        // none of these requests are signed in
        mvc.perform(get("/api/videos/search").param("query", unique))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Public " + unique));
        mvc.perform(get("/api/users/search").param("query", "channel " + unique))
                .andExpect(jsonPath("$.items[0].id").value(userId))
                .andExpect(jsonPath("$.items[0].videoCount").value(1))
                .andExpect(jsonPath("$.items[0].email").doesNotExist());
        mvc.perform(get("/api/users/search").param("query", unique + "@example"))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/users/" + userId + "/videos"))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void rejectsBadFiles() throws Exception {
        byte[] text = "just some text, not a video".getBytes(StandardCharsets.UTF_8);
        upload("fake.mp4", text).andExpect(status().isUnsupportedMediaType());
        upload("notes.txt", mp4(100)).andExpect(status().isUnsupportedMediaType());
        upload("program.exe", mp4(100)).andExpect(status().isUnsupportedMediaType());
        upload("fake.avi", text).andExpect(status().isUnsupportedMediaType());
        upload("empty.mp4", new byte[0]).andExpect(status().isBadRequest());
        upload("big.mp4", mp4(1024 * 1024 + 1)).andExpect(status().is(413));
        mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", mp4(100)))
                        .param("title", "x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsOtherVideoFormats() throws Exception {
        byte[] ts = new byte[400];
        ts[0] = ts[188] = 0x47;
        accepts("a.mov", bytes("\0\0\0\u0014ftypqt  "), "video/quicktime");
        accepts("a.3gp", bytes("\0\0\0\u0018ftyp3gp4"), "video/3gpp");
        accepts("a.mkv", bytes("\u001A\u0045\u00DF\u00A3....matroska"), "video/x-matroska");
        accepts("a.webm", bytes("\u001A\u0045\u00DF\u00A3....webm"), "video/webm");
        accepts("a.avi", bytes("RIFF....AVI LIST"), "video/x-msvideo");
        accepts("a.wmv", bytes("\u0030\u0026\u00B2\u0075\u008E\u0066\u00CF\u0011"), "video/x-ms-wmv");
        accepts("a.flv", bytes("FLV\u0001"), "video/x-flv");
        accepts("a.mpg", bytes("\0\0\u0001\u00BA...."), "video/mpeg");
        accepts("a.ts", ts, "video/mp2t");
        accepts("a.ogv", bytes("OggS...."), "video/ogg");
        // a phone may name a QuickTime file .mp4
        accepts("phone.MP4", bytes("\0\0\0\u0014ftypqt  "), "video/quicktime");
    }

    private void accepts(String name, byte[] content, String mimeType) throws Exception {
        String response = upload(name, content).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(response, "$.id")).longValue();
        assertThat(videos.findById(id).orElseThrow().getMimeType()).isEqualTo(mimeType);
    }

    private static byte[] bytes(String latin1) {
        return latin1.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void chunkedUploadCanResumeAndCompleteIsRepeatable() throws Exception {
        byte[] data = mp4(3000);
        String response = mvc.perform(post("/api/videos/upload/sessions").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"filename\":\"a.mp4\",\"totalSize\":3000,\"title\":\"Chunked\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String url = "/api/videos/upload/sessions/" + JsonPath.<String>read(response, "$.sessionId");

        chunk(url, 0, Arrays.copyOfRange(data, 0, 1000)).andExpect(jsonPath("$.receivedBytes").value(1000));
        chunk(url, 0, Arrays.copyOfRange(data, 0, 1000)).andExpect(status().isConflict()); // sent twice
        mvc.perform(post(url + "/complete").header("Authorization", token)).andExpect(status().isConflict());
        chunk(url, 1000, new byte[5000]).andExpect(status().is(413));
        mvc.perform(get(url).header("Authorization", token)).andExpect(jsonPath("$.receivedBytes").value(1000));
        chunk(url, 1000, Arrays.copyOfRange(data, 1000, 3000)).andExpect(jsonPath("$.receivedBytes").value(3000));

        String first = mvc.perform(post(url + "/complete").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        mvc.perform(post(url + "/complete").header("Authorization", token))
                .andExpect(jsonPath("$.id").value((int) JsonPath.read(first, "$.id")));
    }

    /** Only the header matters to the upload check; the rest is filler. */
    private static byte[] mp4(int size) {
        byte[] data = new byte[size];
        byte[] header = "\0\0\0\u0018ftypisom".getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(header, 0, data, 0, header.length);
        return data;
    }

    private ResultActions upload(String name, byte[] content) throws Exception {
        return mvc.perform(multipart("/api/videos/upload")
                .file(new MockMultipartFile("file", name, "video/mp4", content))
                .param("title", "Test upload")
                .header("Authorization", token));
    }

    private ResultActions chunk(String url, long offset, byte[] bytes) throws Exception {
        return mvc.perform(put(url).param("offset", String.valueOf(offset)).header("Authorization", token)
                .contentType(MediaType.APPLICATION_OCTET_STREAM).content(bytes));
    }
}
