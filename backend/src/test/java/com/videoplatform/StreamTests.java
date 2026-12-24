package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.repository.VideoRepository;
import com.videoplatform.service.ByteRange;
import java.nio.charset.StandardCharsets;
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

@SpringBootTest(properties = {"app.storage.root=target/test-storage", "app.upload.min-free-space=1MB"})
@AutoConfigureMockMvc
@Transactional
class StreamTests {

    @Autowired MockMvc mvc;
    @Autowired VideoRepository videos;

    final byte[] data = new byte[5000];
    String token;
    Long id;
    String signedUrl;

    @BeforeEach
    void uploadAVideo() throws Exception {
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) i;
        }
        byte[] header = "\0\0\0\u0018ftypisom".getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(header, 0, data, 0, header.length);

        String account = "{\"name\":\"S\",\"email\":\"%s@example.invalid\",\"password\":\"password123\"}"
                .formatted(UUID.randomUUID());
        token = "Bearer " + JsonPath.<String>read(mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(account))
                .andReturn().getResponse().getContentAsString(), "$.token");
        String response = mvc.perform(multipart("/api/videos/upload")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", data))
                        .param("title", "Stream").header("Authorization", token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        id = ((Number) JsonPath.read(response, "$.id")).longValue();
        // exercise the private case: a video that is not ready yet
        videos.findById(id).orElseThrow().setStreamingStatus(StreamingStatus.UNAVAILABLE);
        videos.flush();
        signedUrl = JsonPath.read(mvc.perform(get("/api/videos/" + id).header("Authorization", token))
                .andReturn().getResponse().getContentAsString(), "$.streamUrl");
    }

    @Test
    void sendsTheWholeFileWithoutARange() throws Exception {
        mvc.perform(get("/api/videos/" + id + "/stream").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(header().string("Content-Type", "video/mp4"))
                .andExpect(header().longValue("Content-Length", 5000))
                .andExpect(content().bytes(data));
    }

    @Test
    void sendsRequestedRanges() throws Exception {
        range("bytes=0-999", 0, 999);
        range("bytes=1000-1999", 1000, 1999);
        range("bytes=4000-", 4000, 4999);
        range("bytes=-100", 4900, 4999);
        range("bytes=4990-999999", 4990, 4999);
    }

    @Test
    void rejectsImpossibleRanges() throws Exception {
        for (String bad : new String[] {"bytes=5000-", "bytes=20-10", "bytes=abc", "bytes=-0",
                "bytes=99999999999999999999-"}) {
            play(bad).andExpect(status().is(416)).andExpect(header().string("Content-Range", "bytes */5000"));
        }
        play("items=0-1").andExpect(status().isOk());
    }

    @Test
    void unfinishedVideosNeedPermissionAndReadyVideosArePublic() throws Exception {
        String url = "/api/videos/" + id + "/stream";
        mvc.perform(get(url)).andExpect(status().isNotFound());
        mvc.perform(get(signedUrl)).andExpect(status().isOk());
        mvc.perform(get(signedUrl + "x")).andExpect(status().isNotFound());
        mvc.perform(get(url + "?expires=1&signature=abc")).andExpect(status().isNotFound());
        // a link for this video must not open another one
        mvc.perform(get(signedUrl.replace("/" + id + "/", "/" + (id + 1) + "/")))
                .andExpect(status().isNotFound());

        videos.findById(id).orElseThrow().setStreamingStatus(StreamingStatus.AVAILABLE);
        videos.flush();
        mvc.perform(get(url)).andExpect(status().isOk());
    }

    @Test
    void rangeParsing() {
        assertThat(ByteRange.parse(null, 10)).isNull();
        assertThat(ByteRange.parse("bytes=0-1,4-5", 10)).isNull();
        assertThat(ByteRange.parse("bytes=2-", 10)).isEqualTo(new ByteRange(2, 9));
        assertThatThrownBy(() -> ByteRange.parse("bytes=0-", 0)).isInstanceOf(ByteRange.Unsatisfiable.class);
    }

    private ResultActions play(String range) throws Exception {
        return mvc.perform(get(signedUrl).header("Range", range));
    }

    private void range(String header, int from, int to) throws Exception {
        play(header).andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes " + from + "-" + to + "/5000"))
                .andExpect(header().longValue("Content-Length", to - from + 1))
                .andExpect(content().bytes(Arrays.copyOfRange(data, from, to + 1)));
    }
}
