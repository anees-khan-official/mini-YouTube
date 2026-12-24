package com.videoplatform.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import com.videoplatform.dto.AssistantRequest.Message;
import com.videoplatform.dto.AssistantRequest.Role;
import com.videoplatform.dto.AssistantResponse;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What is sent to Claude and how its answers are read, against a stand-in server on this machine. */
class AssistantServiceTests {

    private static final List<Message> QUESTION = List.of(
            new Message(Role.ASSISTANT, "Hello"),
            new Message(Role.USER, "How do I upload?"));

    private HttpServer server;
    private AssistantService assistant;
    private int status = 200;
    private String answer;
    private String sentBody;
    private String sentBeta;
    private String sentKey;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            sentBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            sentBeta = exchange.getRequestHeaders().getFirst("anthropic-beta");
            sentKey = exchange.getRequestHeaders().getFirst("authorization");
            byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        System.setProperty("anthropic.baseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
        assistant = new AssistantService("test-key", false);
    }

    @AfterEach
    void stop() {
        System.clearProperty("anthropic.baseUrl");
        assistant.close();
        server.stop(0);
    }

    @Test
    void signedInQuestionsAreAnsweredByClaude() {
        answer = message("end_turn", "[{\"type\":\"text\",\"text\":\"Press the camera button.\"}]");

        AssistantResponse response = assistant.answer(QUESTION, true);

        assertThat(response).isEqualTo(new AssistantResponse("Press the camera button.", true));
        assertThat(sentKey).isEqualTo("Bearer test-key");
        assertThat(sentBody).contains("\"claude-opus-5-6\"", "How do I upload?", "\"fallbacks\":\"default\"");
        assertThat(sentBeta).contains("server-side-fallback-2026-07-01");
    }

    @Test
    void guestsAreNeverSentToClaude() {
        assertThat(assistant.answer(QUESTION, false).ai()).isFalse();
        assertThat(sentBody).isNull();
    }

    @Test
    void refusalsAndFailuresFallBackToTheBuiltInHelp() {
        answer = message("refusal", "[]");
        assertThat(assistant.answer(QUESTION, true).ai()).isFalse();

        status = 401;
        answer = "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"bad key\"}}";
        AssistantResponse response = assistant.answer(QUESTION, true);
        assertThat(response.ai()).isFalse();
        assertThat(response.reply()).startsWith("Log in, press the camera button");
    }

    private static String message(String stopReason, String content) {
        return "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-opus-5-6\","
                + "\"content\":" + content + ",\"stop_reason\":\"" + stopReason + "\",\"stop_sequence\":null,"
                + "\"usage\":{\"input_tokens\":10,\"output_tokens\":5}}";
    }
}
