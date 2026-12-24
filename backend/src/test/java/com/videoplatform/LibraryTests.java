package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.repository.VideoRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Likes, watch later, history, subscriptions, trending, channel analytics and feedback. */
@SpringBootTest(properties = "app.storage.root=target/test-storage")
@AutoConfigureMockMvc
@Transactional
class LibraryTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired JdbcClient jdbc;

    @Test
    void likesWatchLaterAndHistoryBelongToTheAccount() throws Exception {
        String owner = register("lib-owner@example.invalid");
        String viewer = register("lib-viewer@example.invalid");
        Long id = createVideo("lib-owner@example.invalid").getId();
        String video = "/api/videos/" + id;

        mvc.perform(put(video + "/like")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/liked")).andExpect(status().isUnauthorized());

        // liking twice still counts once
        mvc.perform(as(put(video + "/like"), viewer)).andExpect(jsonPath("$.likes").value(1));
        mvc.perform(as(put(video + "/like"), viewer)).andExpect(jsonPath("$.likes").value(1))
                .andExpect(jsonPath("$.liked").value(true));
        mvc.perform(as(put(video + "/watch-later"), viewer)).andExpect(jsonPath("$.saved").value(true));
        mvc.perform(get(video + "/reactions")).andExpect(jsonPath("$.likes").value(1))
                .andExpect(jsonPath("$.liked").value(false));
        mvc.perform(as(get("/api/me/liked"), viewer)).andExpect(jsonPath("$.items[0].id").value(id.intValue()));
        mvc.perform(as(get("/api/me/watch-later"), viewer)).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(as(get("/api/me/liked"), owner)).andExpect(jsonPath("$.totalItems").value(0));

        // watched twice, listed once; clearing keeps the view count
        mvc.perform(as(post(video + "/views"), viewer)).andExpect(status().isOk());
        mvc.perform(as(post(video + "/views"), viewer)).andExpect(status().isOk());
        mvc.perform(as(get("/api/me/history"), viewer)).andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id.intValue()));
        mvc.perform(as(delete("/api/me/history"), viewer)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/me/history"), viewer)).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get(video)).andExpect(jsonPath("$.views").value(2))
                .andExpect(jsonPath("$.uploaderVerified").value(false));

        mvc.perform(as(delete(video + "/like"), viewer)).andExpect(jsonPath("$.likes").value(0));
        mvc.perform(as(delete(video + "/watch-later"), viewer)).andExpect(jsonPath("$.saved").value(false));
    }

    @Test
    void subscribingListsTheChannelAndItsVideos() throws Exception {
        String owner = register("lib-channel@example.invalid");
        String viewer = register("lib-fan@example.invalid");
        Video created = createVideo("lib-channel@example.invalid");
        Long channel = created.getUploadedBy().getId();
        String url = "/api/users/" + channel + "/subscription";

        mvc.perform(put(url)).andExpect(status().isUnauthorized());
        mvc.perform(as(put(url), owner)).andExpect(status().isBadRequest());
        mvc.perform(as(put(url), viewer)).andExpect(jsonPath("$.subscribers").value(1));
        mvc.perform(as(put(url), viewer)).andExpect(jsonPath("$.subscribers").value(1));
        mvc.perform(get(url)).andExpect(jsonPath("$.subscribed").value(false));
        mvc.perform(as(get("/api/me/subscriptions"), viewer)).andExpect(jsonPath("$[0].id").value(channel.intValue()));
        mvc.perform(as(get("/api/me/subscriptions/videos"), viewer))
                .andExpect(jsonPath("$.items[0].id").value(created.getId().intValue()));
        mvc.perform(as(delete(url), viewer)).andExpect(jsonPath("$.subscribers").value(0));
        mvc.perform(as(get("/api/me/subscriptions/videos"), viewer)).andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void trendingPutsTheMostViewedFirst() throws Exception {
        register("lib-trend@example.invalid");
        String word = "trend" + UUID.randomUUID().toString().substring(0, 8);
        Long older = createVideo("lib-trend@example.invalid").getId();
        Long newer = createVideo("lib-trend@example.invalid").getId();
        videos.findById(older).orElseThrow().setTitle(word);
        videos.findById(newer).orElseThrow().setTitle(word);
        videos.flush();
        mvc.perform(post("/api/videos/" + older + "/views")).andExpect(status().isOk());

        assertThat(order("/api/videos?size=50", older, newer)).containsExactly(newer, older);
        assertThat(order("/api/videos?size=50&sort=TRENDING", older, newer)).containsExactly(older, newer);
    }

    @Test
    void analyticsCountOnlyYourOwnChannel() throws Exception {
        String owner = register("lib-stats@example.invalid");
        String viewer = register("lib-stats-fan@example.invalid");
        Video video = createVideo("lib-stats@example.invalid");
        Video other = createVideo("lib-stats-fan@example.invalid");
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/videos/" + video.getId() + "/views")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/videos/" + other.getId() + "/views")).andExpect(status().isOk());
        mvc.perform(as(put("/api/users/" + video.getUploadedBy().getId() + "/subscription"), viewer))
                .andExpect(status().isOk());
        mvc.perform(as(put("/api/videos/" + video.getId() + "/like"), viewer)).andExpect(status().isOk());
        mvc.perform(as(put("/api/videos/" + video.getId() + "/like"), owner)).andExpect(status().isOk());
        // a like on someone else's video is not yours
        mvc.perform(as(put("/api/videos/" + other.getId() + "/like"), owner)).andExpect(status().isOk());
        // one of the likes was given three days ago
        jdbc.sql("""
                        update video_likes set created_at = now() - interval '3 days'
                        where video_id = :video and user_id <> :owner""")
                .param("video", video.getId())
                .param("owner", video.getUploadedBy().getId())
                .update();
        // one view two days ago, one before the week that the graph shows
        backdateOneView(video.getId(), 2);
        backdateOneView(video.getId(), 10);

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Karachi"));
        mvc.perform(get("/api/me/analytics")).andExpect(status().isUnauthorized());
        mvc.perform(as(get("/api/me/analytics?zone=Asia/Karachi"), owner))
                .andExpect(jsonPath("$.totalViews").value(3))
                .andExpect(jsonPath("$.totalLikes").value(2))
                .andExpect(jsonPath("$.days[3].likes").value(1))
                .andExpect(jsonPath("$.days[6].likes").value(1))
                .andExpect(jsonPath("$.totalSubscribers").value(1))
                .andExpect(jsonPath("$.videoCount").value(1))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].date").value(today.minusDays(6).toString()))
                .andExpect(jsonPath("$.days[4].views").value(1))
                .andExpect(jsonPath("$.days[5].views").value(0))
                .andExpect(jsonPath("$.days[6].date").value(today.toString()))
                .andExpect(jsonPath("$.days[6].views").value(1));
        // the month includes the older view, and lists the watched video
        mvc.perform(as(get("/api/me/analytics?zone=Asia/Karachi&days=30"), owner))
                .andExpect(jsonPath("$.days.length()").value(30))
                .andExpect(jsonPath("$.days[19].views").value(1))
                .andExpect(jsonPath("$.topVideos.length()").value(1))
                .andExpect(jsonPath("$.topVideos[0].views").value(3))
                .andExpect(jsonPath("$.topVideos[0].totalViews").value(3))
                .andExpect(jsonPath("$.topVideos[0].likes").value(2));
        mvc.perform(as(get("/api/me/analytics?zone=Asia/Karachi"), owner))
                .andExpect(jsonPath("$.topVideos[0].views").value(2))
                .andExpect(jsonPath("$.topVideos[0].totalViews").value(3));
        // a video nobody watched this week is not among this week's top videos
        jdbc.sql("update video_views set viewed_at = now() - interval '10 days' where video_id = :video")
                .param("video", video.getId())
                .update();
        mvc.perform(as(get("/api/me/analytics?zone=Asia/Karachi"), owner))
                .andExpect(jsonPath("$.topVideos.length()").value(0));
        // an unknown zone is not an error
        mvc.perform(as(get("/api/me/analytics?zone=nowhere"), owner)).andExpect(status().isOk());
    }

    @Test
    void aVideoIsContinuedWhereItWasLeft() throws Exception {
        register("lib-pos-owner@example.invalid");
        String viewer = register("lib-pos@example.invalid");
        Video video = createVideo("lib-pos-owner@example.invalid");
        video.setDurationSeconds(200L);
        videos.saveAndFlush(video);
        String url = "/api/me/positions/" + video.getId();

        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(as(get(url), viewer)).andExpect(jsonPath("$.seconds").value(0));
        savePosition(url, viewer, -1).andExpect(status().isBadRequest());
        savePosition(url, viewer, 80).andExpect(status().isNoContent());
        mvc.perform(as(get(url), viewer)).andExpect(jsonPath("$.seconds").value(80));
        savePosition(url, viewer, 195); // as good as finished
        mvc.perform(as(get(url), viewer)).andExpect(jsonPath("$.seconds").value(0));

        savePosition(url, viewer, 80);
        mvc.perform(as(delete("/api/me/history"), viewer)).andExpect(status().isNoContent());
        mvc.perform(as(get(url), viewer)).andExpect(jsonPath("$.seconds").value(0));

        // nothing is kept or given while the history is paused
        savePosition(url, viewer, 80);
        mvc.perform(as(put("/api/me/preferences"), viewer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"saveHistory\":false}")).andExpect(status().isOk());
        mvc.perform(as(get(url), viewer)).andExpect(jsonPath("$.seconds").value(0));
        savePosition(url, viewer, 120);
        mvc.perform(as(put("/api/me/preferences"), viewer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"saveHistory\":true}")).andExpect(status().isOk());
        mvc.perform(as(get(url), viewer)).andExpect(jsonPath("$.seconds").value(80));
    }

    private ResultActions savePosition(String url, String token, long seconds) throws Exception {
        return mvc.perform(as(put(url), token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"seconds\":" + seconds + "}"));
    }

    /** Moves one view that is still from today into the past. */
    private void backdateOneView(Long videoId, int days) {
        jdbc.sql("""
                        update video_views set viewed_at = now() - make_interval(days => :days)
                        where id = (select max(id) from video_views
                                    where video_id = :video and viewed_at > now() - interval '1 hour')""")
                .param("days", days)
                .param("video", videoId)
                .update();
    }

    @Test
    void feedbackNeedsALoginAndAMessage() throws Exception {
        String viewer = register("lib-feedback@example.invalid");
        mvc.perform(feedback("{\"message\":\"Nice\"}")).andExpect(status().isUnauthorized());
        mvc.perform(as(feedback("{\"message\":\"  \"}"), viewer)).andExpect(status().isBadRequest());
        mvc.perform(as(feedback("{\"message\":\"Nice\"}"), viewer)).andExpect(status().isCreated());
    }

    /** Where the two videos come in a list. */
    private List<Long> order(String url, Long first, Long second) throws Exception {
        String response = mvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<List<Integer>>read(response, "$.items[*].id").stream()
                .map(Integer::longValue)
                .filter(id -> id.equals(first) || id.equals(second))
                .toList();
    }

    private Video createVideo(String ownerEmail) {
        Video video = new Video();
        video.setTitle("Library");
        video.setOriginalFilename("a.mp4");
        video.setStoredFilename("lib-" + UUID.randomUUID() + ".mp4");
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

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, token);
    }

    private static MockHttpServletRequestBuilder feedback(String body) {
        return post("/api/feedback").contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
