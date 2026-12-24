package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.Role;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.repository.VideoRepository;
import com.videoplatform.service.AdminPromoter;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Comments, reports and the admin list, playlists and own thumbnails. */
@SpringBootTest(properties = {"app.storage.root=target/test-storage",
        "app.admin-emails= comm-admin@example.invalid ,comm-nobody@example.invalid"})
@AutoConfigureMockMvc
@Transactional
class CommunityTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired AdminPromoter promoter;

    @Test
    void commentsAndReplies() throws Exception {
        String owner = register("comm-owner@example.invalid");
        String viewer = register("comm-viewer@example.invalid");
        String other = register("comm-other@example.invalid");
        Long id = createVideo("comm-owner@example.invalid").getId();
        String comments = "/api/videos/" + id + "/comments";

        mvc.perform(post(comments).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(as(json(post(comments), "{\"text\":\"   \"}"), viewer)).andExpect(status().isBadRequest());

        int first = id(mvc.perform(as(json(post(comments), "{\"text\":\" First <b> \"}"), viewer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("First <b>"))
                .andExpect(jsonPath("$.canDelete").value(true))
                .andReturn().getResponse().getContentAsString());
        int reply = id(mvc.perform(as(json(post(comments), "{\"text\":\"Thanks\",\"parentId\":" + first + "}"), owner))
                .andExpect(jsonPath("$.creator").value(true))
                .andReturn().getResponse().getContentAsString());
        // answering a reply stays in the same conversation
        mvc.perform(as(json(post(comments), "{\"text\":\"Me too\",\"parentId\":" + reply + "}"), other))
                .andExpect(jsonPath("$.parentId").value(first));

        mvc.perform(get(comments))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].replies").value(2))
                .andExpect(jsonPath("$.items[0].canDelete").value(false))
                .andExpect(jsonPath("$.totalComments").value(3));
        mvc.perform(get("/api/videos/" + id + "/reactions")).andExpect(jsonPath("$.comments").value(3));
        mvc.perform(get("/api/comments/" + first + "/replies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].text").value("Thanks"))
                .andExpect(jsonPath("$.items[1].text").value("Me too"));

        // another video's comment cannot be answered
        Long second = createVideo("comm-owner@example.invalid").getId();
        mvc.perform(as(json(post("/api/videos/" + second + "/comments"),
                "{\"text\":\"x\",\"parentId\":" + first + "}"), viewer)).andExpect(status().isNotFound());

        mvc.perform(as(delete("/api/comments/" + first), other)).andExpect(status().isForbidden());
        // the owner of the video may remove any comment; replies go with it
        mvc.perform(as(delete("/api/comments/" + first), owner)).andExpect(status().isNoContent());
        mvc.perform(get(comments)).andExpect(jsonPath("$.totalComments").value(0));
    }

    @Test
    void commentsKeepEmojiAndStickers() throws Exception {
        String viewer = register("comm-emoji@example.invalid");
        String comments = "/api/videos/" + createVideo("comm-emoji@example.invalid").getId() + "/comments";

        for (String text : List.of("Zabardast \uD83D\uDD25\uD83D\uDE02 \u2764\uFE0F", "[sticker:wah]")) {
            mvc.perform(as(json(post(comments), "{\"text\":\"" + text + "\"}"), viewer))
                    .andExpect(status().isCreated());
            mvc.perform(get(comments)).andExpect(jsonPath("$.items[?(@.text == '" + text + "')]").exists());
        }
    }

    @Test
    void commentsOfAPrivateVideoStayPrivate() throws Exception {
        String owner = register("comm-private@example.invalid");
        Video video = createVideo("comm-private@example.invalid");
        String comments = "/api/videos/" + video.getId() + "/comments";
        int first = id(mvc.perform(as(json(post(comments), "{\"text\":\"note\"}"), owner))
                .andReturn().getResponse().getContentAsString());
        video.setStreamingStatus(StreamingStatus.UNAVAILABLE);
        videos.saveAndFlush(video);

        mvc.perform(get(comments)).andExpect(status().isNotFound());
        mvc.perform(get("/api/comments/" + first + "/replies")).andExpect(status().isNotFound());
        mvc.perform(as(get(comments), owner)).andExpect(status().isOk());
    }

    @Test
    void reportsReachOnlyAdmins() throws Exception {
        String owner = register("comm-uploader@example.invalid");
        String viewer = register("comm-reporter@example.invalid");
        String admin = register("comm-admin@example.invalid");
        Long id = createVideo("comm-uploader@example.invalid").getId();
        String report = "/api/videos/" + id + "/report";

        mvc.perform(as(json(post(report), "{\"reason\":\"SPAM\"}"), owner)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post(report), "{\"reason\":\"nonsense\"}"), viewer)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post(report), "{\"reason\":\"SPAM\",\"details\":\"ads\"}"), viewer))
                .andExpect(status().isNoContent());
        mvc.perform(as(json(post(report), "{\"reason\":\"HATE\"}"), viewer)).andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/reports")).andExpect(status().isUnauthorized());
        mvc.perform(as(get("/api/admin/reports"), admin)).andExpect(status().isForbidden());

        promoter.promote(); // what happens at startup for ADMIN_EMAILS
        assertThat(users.findByEmailIgnoreCase("comm-admin@example.invalid").orElseThrow().getRole())
                .isEqualTo(Role.ADMIN);

        String list = mvc.perform(as(get("/api/admin/reports"), admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        // counted once per account, with the first reason
        assertThat(JsonPath.<java.util.List<String>>read(list, "$.items[?(@.video.id==" + id + ")].reports[*].reason"))
                .containsExactly("SPAM");

        mvc.perform(as(delete("/api/admin/reports/" + id), viewer)).andExpect(status().isForbidden());
        mvc.perform(as(delete("/api/admin/reports/" + id), admin)).andExpect(status().isNoContent());
        String after = mvc.perform(as(get("/api/admin/reports"), admin))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<java.util.List<Object>>read(after, "$.items[?(@.video.id==" + id + ")]")).isEmpty();

        // an admin may delete somebody else's video
        mvc.perform(as(delete("/api/videos/" + id), admin)).andExpect(status().isNoContent());
    }

    @Test
    void playlistsArePrivate() throws Exception {
        String owner = register("comm-lists@example.invalid");
        String other = register("comm-snoop@example.invalid");
        Long first = createVideo("comm-lists@example.invalid").getId();
        Long second = createVideo("comm-lists@example.invalid").getId();

        mvc.perform(get("/api/me/playlists")).andExpect(status().isUnauthorized());
        int list = id(mvc.perform(as(json(post("/api/me/playlists"),
                        "{\"name\":\" Cooking \",\"videoId\":" + first + "}"), owner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cooking"))
                .andExpect(jsonPath("$.videoCount").value(1))
                .andExpect(jsonPath("$.contains").value(true))
                .andReturn().getResponse().getContentAsString());
        String url = "/api/me/playlists/" + list;

        mvc.perform(as(put(url + "/videos/" + second), owner)).andExpect(status().isNoContent());
        mvc.perform(as(put(url + "/videos/" + second), owner)).andExpect(status().isNoContent());
        mvc.perform(as(get(url), owner)).andExpect(jsonPath("$.videos.totalItems").value(2))
                .andExpect(jsonPath("$.videos.items[0].id").value(first.intValue()));
        mvc.perform(as(get("/api/me/playlists?videoId=" + second), owner))
                .andExpect(jsonPath("$[0].contains").value(true));

        mvc.perform(as(get(url), other)).andExpect(status().isNotFound());
        mvc.perform(as(put(url + "/videos/" + first), other)).andExpect(status().isNotFound());
        mvc.perform(as(delete(url + "/videos/" + first), other)).andExpect(status().isNotFound());
        mvc.perform(as(json(put(url), "{\"name\":\"Mine\"}"), other)).andExpect(status().isNotFound());
        mvc.perform(as(delete(url), other)).andExpect(status().isNotFound());

        mvc.perform(as(delete(url + "/videos/" + first), owner)).andExpect(status().isNoContent());
        mvc.perform(as(json(put(url), "{\"name\":\"Food\"}"), owner)).andExpect(status().isNoContent());
        mvc.perform(as(get(url), owner)).andExpect(jsonPath("$.name").value("Food"))
                .andExpect(jsonPath("$.videos.totalItems").value(1));
        mvc.perform(as(delete(url), owner)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/me/playlists"), owner)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void ownerChoosesAThumbnail() throws Exception {
        String owner = register("comm-thumb@example.invalid");
        String other = register("comm-thief@example.invalid");
        Long id = createVideo("comm-thumb@example.invalid").getId();
        String url = "/api/videos/" + id + "/thumbnail";

        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_ARGB), "png", png);
        MockMultipartFile picture = new MockMultipartFile("file", "a.png", "image/png", png.toByteArray());

        mvc.perform(multipart(HttpMethod.PUT, url).file(picture)).andExpect(status().isUnauthorized());
        mvc.perform(as(multipart(HttpMethod.PUT, url).file(picture), other)).andExpect(status().isForbidden());
        mvc.perform(as(multipart(HttpMethod.PUT, url)
                        .file(new MockMultipartFile("file", "a.png", "image/png", "<svg/>".getBytes())), owner))
                .andExpect(status().isUnsupportedMediaType());

        String body = mvc.perform(as(multipart(HttpMethod.PUT, url).file(picture), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customThumbnail").value(true))
                .andReturn().getResponse().getContentAsString();
        String link = JsonPath.read(body, "$.thumbnailUrl");
        assertThat(link).startsWith(url + "?v=");

        byte[] served = mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn().getResponse().getContentAsByteArray();
        BufferedImage stored = ImageIO.read(new java.io.ByteArrayInputStream(served));
        assertThat(stored.getWidth()).isEqualTo(960);
        assertThat(stored.getHeight()).isEqualTo(480);

        mvc.perform(as(delete(url), owner)).andExpect(jsonPath("$.customThumbnail").value(false))
                .andExpect(jsonPath("$.thumbnailUrl").doesNotExist());
    }

    private Video createVideo(String ownerEmail) {
        Video video = new Video();
        video.setTitle("Community");
        video.setOriginalFilename("a.mp4");
        video.setStoredFilename("comm-" + UUID.randomUUID() + ".mp4");
        video.setStoragePath("originals/" + video.getStoredFilename());
        video.setMimeType("video/mp4");
        video.setFileSize(1L);
        video.setStreamingStatus(StreamingStatus.AVAILABLE);
        video.setUploadedBy(users.findByEmailIgnoreCase(ownerEmail).orElseThrow());
        return videos.saveAndFlush(video);
    }

    private String register(String email) throws Exception {
        String body = "{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email);
        String response = mvc.perform(json(post("/api/auth/register"), body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }

    private static int id(String json) {
        return JsonPath.read(json, "$.id");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static <T extends org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?>> T as(
            T request, String token) {
        request.header(HttpHeaders.AUTHORIZATION, token);
        return request;
    }
}
