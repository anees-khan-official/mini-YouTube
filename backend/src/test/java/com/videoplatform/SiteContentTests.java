package com.videoplatform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.videoplatform.entity.Role;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.service.AdminPromoter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import com.jayway.jsonpath.JsonPath;

/** The texts an admin edits: everyone reads them, only an admin can change or reset them. */
@SpringBootTest(properties = {"app.storage.root=target/test-storage", "app.admin-emails=site-admin@example.invalid"})
@AutoConfigureMockMvc
@Transactional
class SiteContentTests {

    private static final String BODY = """
            {"siteName":"  Vistora  ","hero":{"title1":"Hello","title2":"","tagline":"One • Two","buttonText":"Go"},
             "faqs":[{"question":" Why? ","answer":"Because."}],
             "guide":[{"title":"Start","steps":["Do this","Then that"]}]}""";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AdminPromoter promoter;

    @Test
    void anAdminEditsAndEveryoneReads() throws Exception {
        String admin = register("site-admin@example.invalid");
        String user = register("site-user@example.invalid");
        promoter.promote();
        org.assertj.core.api.Assertions.assertThat(users.findByEmailIgnoreCase("site-admin@example.invalid")
                .orElseThrow().getRole()).isEqualTo(Role.ADMIN);

        // nothing edited yet: every part is null, so the website shows its own texts
        mvc.perform(get("/api/site-content")).andExpect(status().isOk())
                .andExpect(jsonPath("$.siteName").value((Object) null)).andExpect(jsonPath("$.faqs").value((Object) null));

        mvc.perform(put("/api/admin/site-content").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/admin/site-content").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/site-content").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"faqs\":[{\"question\":\"\",\"answer\":\"x\"}]}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/admin/site-content").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.siteName").value("Vistora"));

        // a visitor who is not signed in sees the change; empty texts count as never edited
        mvc.perform(get("/api/site-content")).andExpect(status().isOk())
                .andExpect(jsonPath("$.siteName").value("Vistora"))
                .andExpect(jsonPath("$.hero.title1").value("Hello"))
                .andExpect(jsonPath("$.hero.title2").value((Object) null))
                .andExpect(jsonPath("$.faqs[0].question").value("Why?"))
                .andExpect(jsonPath("$.guide[0].steps.length()").value(2));

        // the app is installed under the name set now: the manifest follows the website name
        mvc.perform(get("/api/manifest.webmanifest")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-cache")))
                .andExpect(jsonPath("$.name").value("Vistora")).andExpect(jsonPath("$.short_name").value("Vistora"))
                .andExpect(jsonPath("$.start_url").value("/")).andExpect(jsonPath("$.icons.length()").value(3));
        mvc.perform(put("/api/admin/site-content").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"siteName\":\"Brand New Name Here\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/manifest.webmanifest"))
                .andExpect(jsonPath("$.name").value("Brand New Name Here"))
                .andExpect(jsonPath("$.short_name").value("Brand New Na"));

        mvc.perform(delete("/api/admin/site-content").header("Authorization", user)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/site-content").header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/site-content")).andExpect(jsonPath("$.faqs").value((Object) null));
        mvc.perform(get("/api/manifest.webmanifest")).andExpect(jsonPath("$.name").value("Vistora"));
    }

    private String register(String email) throws Exception {
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }
}
