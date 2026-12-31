package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.entity.Role;
import com.videoplatform.repository.UserRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** ADMIN_EMAIL and ADMIN_PASSWORD make an account that logs in with the normal form and has the admin rights. */
@SpringBootTest(properties = {"app.storage.root=target/test-storage",
        "app.admin-email=Owner-Test@example.invalid", "app.admin-password=owner-pass-1234", "app.admin-name=Owner"})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AdminOwnerTests {

    private static final String EMAIL = "owner-test@example.invalid";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;

    @Test
    void theOwnerLogsInNormallyAndIsAnAdmin() throws Exception {
        // created when the backend started, with the email in lower case
        assertThat(users.findByEmailIgnoreCase(EMAIL).orElseThrow().getRole()).isEqualTo(Role.ADMIN);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
        String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"owner-pass-1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.<String>read(response, "$.token");

        mvc.perform(get("/api/admin/reports").header("Authorization", token)).andExpect(status().isOk());
    }

    @AfterAll
    void removeTheAccount() {
        users.findByEmailIgnoreCase(EMAIL).ifPresent(users::delete);
    }
}
