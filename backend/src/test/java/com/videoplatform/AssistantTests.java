package com.videoplatform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The help assistant as it works without an AI key. */
@SpringBootTest(properties = "app.storage.root=target/test-storage")
@AutoConfigureMockMvc
class AssistantTests {

    @Autowired MockMvc mvc;

    @Test
    void guestsGetBuiltInHelpInTheirLanguage() throws Exception {
        mvc.perform(get("/api/assistant")).andExpect(jsonPath("$.ai").value(false));
        mvc.perform(ask("USER", "How do I change my channel name?"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ai").value(false))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.startsWith("Open Settings, then Channel")));
        mvc.perform(ask("USER", "video upload kaise karu?"))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.startsWith("Login karein")));
        mvc.perform(ask("USER", "what is the weather"))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.startsWith("I don't have an answer")));
    }

    @Test
    void refusesEmptyLongAndWronglyOrderedRequests() throws Exception {
        mvc.perform(json("{\"messages\":[]}")).andExpect(status().isBadRequest());
        mvc.perform(json("{\"messages\":[null]}")).andExpect(status().isBadRequest());
        mvc.perform(ask("USER", "   ")).andExpect(status().isBadRequest());
        mvc.perform(ask("USER", "a".repeat(2001))).andExpect(status().isBadRequest());
        mvc.perform(ask("ASSISTANT", "Hello")).andExpect(status().isBadRequest());
    }

    private static MockHttpServletRequestBuilder ask(String role, String text) {
        return json("{\"messages\":[{\"role\":\"" + role + "\",\"text\":\"" + text + "\"}]}");
    }

    private static MockHttpServletRequestBuilder json(String body) {
        return post("/api/assistant").contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
