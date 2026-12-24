package com.videoplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.videoplatform.service.Mailer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PasswordResetTests {

    private static final String EMAIL = "reset-me@example.invalid";

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @MockitoBean Mailer mailer;

    @BeforeEach
    void emailIsSetUp() {
        when(mailer.isConfigured()).thenReturn(true);
    }

    @Test
    void theEmailedCodeSetsANewPasswordOnce() throws Exception {
        String oldToken = register();
        forgot(EMAIL).andExpect(status().isOk()).andExpect(jsonPath("$.emailConfigured").value(true));
        // the same answer for an address without an account, and no email
        forgot("nobody@example.invalid").andExpect(status().isOk())
                .andExpect(jsonPath("$.emailConfigured").value(true));
        // asking again straight away sends nothing
        forgot(EMAIL).andExpect(status().isOk());
        String code = sentCode();

        String response = reset(EMAIL, code, "brand-new-pass").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newToken = "Bearer " + JsonPath.<String>read(response, "$.token");

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, oldToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, newToken)).andExpect(status().isOk());
        login("password123").andExpect(status().isUnauthorized());
        login("brand-new-pass").andExpect(status().isOk());
        reset(EMAIL, code, "another-pass-1").andExpect(status().isBadRequest()); // used up
    }

    @Test
    void fiveWrongGuessesEndTheCode() throws Exception {
        register();
        forgot(EMAIL);
        String code = sentCode();
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            reset(EMAIL, wrong, "brand-new-pass").andExpect(status().isBadRequest());
        }
        reset(EMAIL, code, "brand-new-pass").andExpect(status().isBadRequest());
        login("password123").andExpect(status().isOk());
    }

    @Test
    void anOldCodeIsRefused() throws Exception {
        register();
        forgot(EMAIL);
        String code = sentCode();
        jdbc.sql("update password_resets set expires_at = now() - interval '1 second'").update();
        reset(EMAIL, code, "brand-new-pass").andExpect(status().isBadRequest());
        // the code is never stored as it is
        assertThat(jdbc.sql("select code_hash from password_resets").query(String.class).list())
                .noneMatch(code::equals);
    }

    private String sentCode() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer, times(1)).send(eq(EMAIL), anyString(), text.capture());
        Matcher code = Pattern.compile("\\d{6}").matcher(text.getValue());
        assertThat(code.find()).isTrue();
        return code.group();
    }

    private ResultActions forgot(String email) throws Exception {
        return post("/api/auth/forgot-password", "{\"email\":\"%s\"}".formatted(email));
    }

    private ResultActions reset(String email, String code, String password) throws Exception {
        return post("/api/auth/reset-password",
                "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"%s\"}".formatted(email, code, password));
    }

    private ResultActions login(String password) throws Exception {
        return post("/api/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, password));
    }

    private String register() throws Exception {
        String response = post("/api/auth/register",
                "{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(EMAIL))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(response, "$.token");
    }

    private ResultActions post(String url, String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
