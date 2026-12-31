package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.videoplatform.entity.Role;
import com.videoplatform.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The admin panel: every page's data is for admins only, and the actions take effect. */
@SpringBootTest(properties = {"app.storage.root=target/test-storage"})
@AutoConfigureMockMvc
class AdminPanelTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void clean() {
        // the log lines of the test admins stay behind when their accounts go
        jdbc.sql("delete from activity_logs where admin_name = 'Test'").update();
        jdbc.sql("delete from users where email like 'panel-%@example.invalid'").update();
        jdbc.sql("update site_settings set content = replace(content, '\"registrationOpen\":false', '\"registrationOpen\":true') where name = 'site'").update();
        jdbc.sql("delete from users where guest and created_at > now() - interval '10 minutes'").update();
        jdbc.sql("delete from announcements where title in ('Hello', 'News')").update();
    }

    @Test
    void everyPageIsForAdminsOnly() throws Exception {
        String admin = register("panel-admin@example.invalid");
        String user = register("panel-user@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        for (String path : new String[] {"stats", "series", "video-views", "report-stats", "videos", "comments", "playlists",
                "categories", "users", "feedback", "assistant", "announcements", "logs"}) {
            mvc.perform(get("/api/admin/" + path)).andExpect(status().isUnauthorized());
            assertThat(mvc.perform(get("/api/admin/" + path).header("Authorization", user)).andReturn().getResponse().getStatus())
                    .as(path).isEqualTo(403);
            mvc.perform(get("/api/admin/" + path).header("Authorization", admin)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/admin/stats").header("Authorization", admin))
                .andExpect(jsonPath("$.users").isNumber()).andExpect(jsonPath("$.openTickets").isNumber());
        mvc.perform(get("/api/admin/series?days=7").header("Authorization", admin))
                .andExpect(jsonPath("$.views.length()").value(7)).andExpect(jsonPath("$.signups.length()").value(7));
    }

    @Test
    void blockingAUserEndsTheirLoginAndEveryChangeIsLogged() throws Exception {
        String admin = register("panel-admin@example.invalid");
        String user = register("panel-user@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        int userId = userId("panel-user@example.invalid", admin);

        // an admin does not act on their own account, and does not block another admin
        mvc.perform(put("/api/admin/users/" + userId("panel-admin@example.invalid", admin) + "/blocked").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"blocked\":true}")).andExpect(status().isBadRequest());

        mvc.perform(put("/api/admin/users/" + userId + "/blocked").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"blocked\":true}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/users?filter=blocked").header("Authorization", admin))
                .andExpect(jsonPath("$.items[0].email").value("panel-user@example.invalid"));
        // the token it had stops working at once, and it cannot log in again
        mvc.perform(get("/api/auth/me").header("Authorization", user)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"panel-user@example.invalid\",\"password\":\"password123\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/admin/users/" + userId + "/blocked").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"blocked\":false}")).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"panel-user@example.invalid\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/users?filter=active").header("Authorization", admin))
                .andExpect(jsonPath("$.totalItems").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        String logs = mvc.perform(get("/api/admin/logs").header("Authorization", admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(logs).contains("Blocked a user").contains("Unblocked a user");

        mvc.perform(delete("/api/admin/users/" + userId).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/users?query=panel-user").header("Authorization", admin))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void ticketsMessagesAnnouncementsAndTheAssistant() throws Exception {
        String admin = register("panel-admin@example.invalid");
        String user = register("panel-user@example.invalid");
        makeAdmin("panel-admin@example.invalid");

        mvc.perform(json(post("/api/feedback"), "{\"message\":\"[Problem] It broke\"}").header("Authorization", user))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/feedback"), "{\"message\":\"Nice site\"}").header("Authorization", user))
                .andExpect(status().isCreated());
        String tickets = mvc.perform(get("/api/admin/feedback?kind=tickets").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString();
        assertThat(tickets).contains("[Problem] It broke").doesNotContain("Nice site");
        mvc.perform(get("/api/admin/feedback?kind=messages").header("Authorization", admin))
                .andExpect(jsonPath("$.items[0].message").value("Nice site"));
        int ticket = JsonPath.read(tickets, "$.items[0].id");
        mvc.perform(json(put("/api/admin/feedback/" + ticket + "/status"), "{\"status\":\"DONE\"}")
                .header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/feedback?kind=tickets&status=OPEN").header("Authorization", admin))
                .andExpect(jsonPath("$.totalItems").value(0));

        // an announcement is public while it is active
        mvc.perform(json(post("/api/admin/announcements"), "{\"kind\":\"ANNOUNCEMENT\",\"title\":\"Hello\",\"message\":\"All welcome\"}")
                .header("Authorization", admin)).andExpect(status().isCreated());
        mvc.perform(json(post("/api/admin/announcements"), "{\"kind\":\"NOTIFICATION\",\"title\":\"News\",\"message\":\"New\"}")
                .header("Authorization", admin)).andExpect(status().isCreated());
        String shown = mvc.perform(get("/api/announcements")).andExpect(status().isOk())
                .andExpect(jsonPath("$.announcements[0].title").value("Hello"))
                .andExpect(jsonPath("$.notifications[0].title").value("News"))
                .andReturn().getResponse().getContentAsString();
        int announcement = JsonPath.read(shown, "$.announcements[0].id");
        mvc.perform(json(put("/api/admin/announcements/" + announcement + "/active"), "{\"active\":false}")
                .header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/announcements")).andExpect(jsonPath("$.announcements.length()").value(0));
        mvc.perform(post("/api/admin/announcements").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"ANNOUNCEMENT\",\"title\":\"x\",\"message\":\"y\"}"))
                .andExpect(status().isForbidden());

        // switched off, the assistant says so
        mvc.perform(json(put("/api/admin/assistant"), "{\"enabled\":false,\"instructions\":\"Be short\"}")
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(json(post("/api/assistant"), "{\"messages\":[{\"role\":\"USER\",\"text\":\"hi\"}]}"))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.containsString("switched off")));
        // the questions the owner wrote are answered, for anyone and without an AI
        mvc.perform(json(put("/api/admin/assistant"),
                "{\"enabled\":true,\"instructions\":\"\",\"answers\":[{\"question\":\"What is Java?\",\"answer\":\"A programming language.\"}]}")
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(json(post("/api/assistant"), "{\"messages\":[{\"role\":\"USER\",\"text\":\"java kya hai\"}]}"))
                .andExpect(jsonPath("$.reply").value("A programming language.")).andExpect(jsonPath("$.ai").value(false));
        mvc.perform(get("/api/admin/assistant").header("Authorization", admin)).andExpect(jsonPath("$.answers.length()").value(1));
        mvc.perform(json(put("/api/admin/assistant"), "{\"enabled\":true,\"instructions\":\"\",\"answers\":[{\"question\":\"\",\"answer\":\"x\"}]}")
                .header("Authorization", admin)).andExpect(status().isBadRequest());

        // saved without them, the built-in help answers again
        mvc.perform(json(put("/api/admin/assistant"), "{\"enabled\":true,\"instructions\":\"\"}")
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(json(post("/api/assistant"), "{\"messages\":[{\"role\":\"USER\",\"text\":\"java kya hai\"}]}"))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.startsWith("Is ka jawab mere paas nahi")));
        mvc.perform(get("/api/admin/assistant").header("Authorization", admin)).andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void closingRegistrationStopsNewAccounts() throws Exception {
        String admin = register("panel-admin@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        mvc.perform(json(put("/api/admin/site-content"), "{\"settings\":{\"registrationOpen\":false,\"uploadsOpen\":false}}")
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/register"),
                "{\"name\":\"T\",\"email\":\"panel-late@example.invalid\",\"password\":\"password123\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(json(put("/api/admin/site-content"), "{\"settings\":{\"registrationOpen\":true}}")
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/register"),
                "{\"name\":\"T\",\"email\":\"panel-late@example.invalid\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void thePermissionsAreEnforced() throws Exception {
        String admin = register("panel-admin@example.invalid");
        String user = register("panel-user@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        String off = "{\"WATCH.GUEST\":false,\"LIKE.USER\":false,\"COMMENT.USER\":false,"
                + "\"PLAYLIST.USER\":false,\"UPLOAD.USER\":false,\"REPORT.USER\":false}";
        try {
            mvc.perform(json(put("/api/admin/permissions"), off).header("Authorization", admin)).andExpect(status().isOk());

            // guests cannot watch, accounts still can
            mvc.perform(get("/api/videos")).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/videos").header("Authorization", user)).andExpect(status().isOk());
            // the website texts stay public, so the page can still say what is going on
            mvc.perform(get("/api/site-content")).andExpect(status().isOk());

            mvc.perform(json(post("/api/videos/1/comments"), "{\"text\":\"hi\"}").header("Authorization", user))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/videos/1/like").header("Authorization", user)).andExpect(status().isForbidden());
            mvc.perform(json(post("/api/me/playlists"), "{\"name\":\"x\"}").header("Authorization", user))
                    .andExpect(status().isForbidden());
            mvc.perform(json(post("/api/feedback"), "{\"message\":\"hello\"}").header("Authorization", user))
                    .andExpect(status().isForbidden());
            mvc.perform(json(post("/api/videos/1/report"), "{\"reason\":\"SPAM\"}").header("Authorization", user))
                    .andExpect(status().isForbidden());
            mvc.perform(json(post("/api/videos/upload/sessions"), "{\"filename\":\"a.mp4\",\"totalSize\":10,\"title\":\"t\"}")
                    .header("Authorization", user)).andExpect(status().isForbidden());
        } finally {
            mvc.perform(json(put("/api/admin/permissions"), "{}").header("Authorization", admin)).andExpect(status().isOk());
        }
        // all back on: the same actions are no longer stopped by the permissions
        mvc.perform(get("/api/videos")).andExpect(status().isOk());
        assertThat(mvc.perform(json(post("/api/me/playlists"), "{\"name\":\"x\"}").header("Authorization", user))
                .andReturn().getResponse().getStatus()).isEqualTo(201);
    }

    @Test
    void anAccountCanBeGivenAdminPowers() throws Exception {
        String admin = register("panel-admin@example.invalid");
        String user = register("panel-user@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        try {
            mvc.perform(get("/api/admin/videos").header("Authorization", user)).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/powers").header("Authorization", user)).andExpect(jsonPath("$.length()").value(0));

            // the admin gives the user the power to moderate; the other powers stay with the admins
            mvc.perform(json(put("/api/admin/permissions"), "{\"MODERATE.USER\":true}")
                    .header("Authorization", admin)).andExpect(status().isOk());
            mvc.perform(get("/api/admin/videos").header("Authorization", user)).andExpect(status().isOk());
            mvc.perform(get("/api/admin/powers").header("Authorization", user)).andExpect(jsonPath("$[0]").value("MODERATE"));
            mvc.perform(get("/api/admin/users").header("Authorization", user)).andExpect(status().isForbidden());

            // with the power to change the website, the user still cannot change who may do what
            mvc.perform(json(put("/api/admin/permissions"), "{\"MODERATE.USER\":true,\"SITE.USER\":true}")
                    .header("Authorization", admin)).andExpect(status().isOk());
            mvc.perform(json(put("/api/admin/site-content"), "{\"settings\":{\"permissions\":{\"USERS.USER\":true}}}")
                    .header("Authorization", user)).andExpect(status().isOk());
            mvc.perform(json(put("/api/admin/permissions"), "{\"USERS.USER\":true}").header("Authorization", user))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/users").header("Authorization", user)).andExpect(status().isForbidden());
            mvc.perform(json(put("/api/admin/users/" + userId("panel-admin@example.invalid", admin) + "/role"), "{\"role\":\"USER\"}")
                    .header("Authorization", user)).andExpect(status().isForbidden());

            // an admin can switch even the powers of admins off, and back on: the table is always theirs
            mvc.perform(json(put("/api/admin/permissions"),
                    "{\"VIEW.ADMIN\":false,\"SITE.ADMIN\":false,\"COMMENT.GUEST\":true,\"NOPE.USER\":true}")
                    .header("Authorization", admin)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.settings.permissions['NOPE.USER']").doesNotExist());
            mvc.perform(get("/api/admin/stats").header("Authorization", admin)).andExpect(status().isForbidden());
            mvc.perform(json(put("/api/admin/site-content"), "{}").header("Authorization", admin)).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/powers").header("Authorization", admin)).andExpect(jsonPath("$[?(@=='ROLES')]").exists());
            mvc.perform(json(put("/api/admin/permissions"), "{\"VIEW.ADMIN\":true,\"SITE.ADMIN\":true}")
                    .header("Authorization", admin)).andExpect(status().isOk());
            mvc.perform(get("/api/admin/stats").header("Authorization", admin)).andExpect(status().isOk());
            // a guest cannot be given what needs an account, whatever is saved
            mvc.perform(json(post("/api/videos/1/comments"), "{\"text\":\"hi\"}")).andExpect(status().isUnauthorized());
        } finally {
            mvc.perform(json(put("/api/admin/permissions"), "{}").header("Authorization", admin)).andExpect(status().isOk());
        }
    }

    @Test
    void guestsGetATemporaryAccountOnlyWhenAnAdminAllowsIt() throws Exception {
        String admin = register("panel-admin@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        try {
            // by default guests may only watch, so there is no guest account to get
            mvc.perform(post("/api/auth/guest")).andExpect(status().isForbidden());

            mvc.perform(json(put("/api/admin/permissions"), "{\"COMMENT.GUEST\":true}").header("Authorization", admin))
                    .andExpect(status().isOk());
            String response = mvc.perform(post("/api/auth/guest")).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.user.guest").value(true)).andExpect(jsonPath("$.user.name").value("Guest"))
                    .andReturn().getResponse().getContentAsString();
            String guest = "Bearer " + JsonPath.<String>read(response, "$.token");
            String email = JsonPath.read(response, "$.user.email");

            // the guest can do what was switched on, and nothing else
            assertThat(mvc.perform(json(post("/api/videos/1/comments"), "{\"text\":\"hi\"}").header("Authorization", guest))
                    .andReturn().getResponse().getStatus()).isNotEqualTo(403);
            mvc.perform(put("/api/videos/1/like").header("Authorization", guest)).andExpect(status().isForbidden());
            mvc.perform(json(post("/api/me/playlists"), "{\"name\":\"x\"}").header("Authorization", guest))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/stats").header("Authorization", guest)).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/powers").header("Authorization", guest)).andExpect(jsonPath("$.length()").value(0));

            // nobody can sign in to a guest account, and guests are not counted as users
            mvc.perform(json(post("/api/auth/login"), "{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(get("/api/admin/users?query=guest").header("Authorization", admin))
                    .andExpect(jsonPath("$.totalItems").value(0));

            // the guest rules follow the table: watching switched off stops guest accounts too
            mvc.perform(get("/api/videos").header("Authorization", guest)).andExpect(status().isOk());
            mvc.perform(json(put("/api/admin/permissions"), "{\"COMMENT.GUEST\":true,\"WATCH.GUEST\":false}")
                    .header("Authorization", admin)).andExpect(status().isOk());
            mvc.perform(get("/api/videos").header("Authorization", guest)).andExpect(status().isForbidden());

            // and a guest can be given an admin power on purpose
            mvc.perform(json(put("/api/admin/permissions"), "{\"VIEW.GUEST\":true}").header("Authorization", admin))
                    .andExpect(status().isOk());
            mvc.perform(get("/api/admin/powers").header("Authorization", guest)).andExpect(jsonPath("$[0]").value("VIEW"));
            mvc.perform(get("/api/admin/stats").header("Authorization", guest)).andExpect(status().isOk());
        } finally {
            mvc.perform(json(put("/api/admin/permissions"), "{}").header("Authorization", admin)).andExpect(status().isOk());
        }
    }

    @Test
    void theWebsiteAsksTheServerWhatTheCallerMayDo() throws Exception {
        String admin = register("panel-admin@example.invalid");
        String user = register("panel-user@example.invalid");
        makeAdmin("panel-admin@example.invalid");
        try {
            // a visitor: may watch only; an account: may do the rest of the site
            mvc.perform(get("/api/permissions")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.can.WATCH").value(true)).andExpect(jsonPath("$.can.LIKE").value(false))
                    .andExpect(jsonPath("$.guestAccounts").value(false));
            mvc.perform(get("/api/permissions").header("Authorization", user))
                    .andExpect(jsonPath("$.can.LIKE").value(true)).andExpect(jsonPath("$.can.COMMENT").value(true))
                    .andExpect(jsonPath("$.can.MODERATE").value(false));

            // the admin page gets the whole table with the built-in rules in it, and switches one cell
            mvc.perform(get("/api/admin/permissions").header("Authorization", admin))
                    .andExpect(jsonPath("$['COMMENT.USER']").value(true)).andExpect(jsonPath("$['COMMENT.GUEST']").value(false))
                    .andExpect(jsonPath("$['VIEW.ADMIN']").value(true));
            mvc.perform(json(put("/api/admin/permissions/COMMENT.USER"), "{\"allowed\":false}").header("Authorization", admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$['COMMENT.USER']").value(false))
                    .andExpect(jsonPath("$['LIKE.USER']").value(true));
            mvc.perform(get("/api/permissions").header("Authorization", user)).andExpect(jsonPath("$.can.COMMENT").value(false));
            mvc.perform(json(put("/api/admin/permissions/COMMENT.GUEST"), "{\"allowed\":true}").header("Authorization", admin))
                    .andExpect(status().isOk());
            mvc.perform(get("/api/permissions")).andExpect(jsonPath("$.guestAccounts").value(true));

            mvc.perform(json(put("/api/admin/permissions/NOPE.USER"), "{\"allowed\":true}").header("Authorization", admin))
                    .andExpect(status().isBadRequest());
            mvc.perform(json(put("/api/admin/permissions/LIKE.USER"), "{\"allowed\":false}").header("Authorization", user))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/permissions").header("Authorization", user)).andExpect(status().isForbidden());
        } finally {
            mvc.perform(json(put("/api/admin/permissions"), "{}").header("Authorization", admin)).andExpect(status().isOk());
        }
    }

    private int userId(String email, String admin) throws Exception {
        String list = mvc.perform(get("/api/admin/users?query=" + email.replace("Bearer ", "").substring(0, Math.min(5, email.length())))
                .header("Authorization", admin)).andReturn().getResponse().getContentAsString();
        return JsonPath.<java.util.List<Integer>>read(list, "$.items[?(@.email=='" + email + "')].id").get(0);
    }

    private void makeAdmin(String email) {
        users.findByEmailIgnoreCase(email).ifPresent(u -> {
            u.setRole(Role.ADMIN);
            users.save(u);
        });
    }

    private String register(String email) throws Exception {
        String response = mvc.perform(json(post("/api/auth/register"),
                        "{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
