package com.videoplatform.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.videoplatform.dto.AssistantRequest.Message;
import com.videoplatform.dto.AssistantRequest.Role;
import com.videoplatform.dto.AssistantResponse;
import com.videoplatform.exception.ApiException;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Answers questions about using the site: with Claude when it is configured and the visitor is
 * signed in, otherwise from {@link HelpTexts}. Only the typed messages are sent to Claude, never
 * the account's name or email.
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    static final String MODEL = "claude-opus-5-6";

    private final AnthropicClient client;
    /** What the admin decided; null in the unit tests, where the assistant is always on. */
    private final AssistantSettings settings;

    AssistantService(String apiKey, boolean useSignIn) {
        this(apiKey, useSignIn, null);
    }

    @Autowired
    AssistantService(@Value("${app.assistant.api-key}") String apiKey,
            @Value("${app.assistant.use-sign-in}") boolean useSignIn, AssistantSettings settings) {
        this.settings = settings;
        if (apiKey.isBlank() && !useSignIn) {
            client = null;
            return;
        }
        var builder = AnthropicOkHttpClient.builder().fromEnv()
                .timeout(Duration.ofSeconds(60))
                .maxRetries(1);
        if (!apiKey.isBlank()) {
            builder.apiKey(apiKey.strip());
        }
        client = builder.build();
    }

    public boolean usesAi(boolean signedIn) {
        return signedIn && client != null;
    }

    /** Switched off by an admin. */
    public boolean enabled() {
        return settings == null || settings.get().enabled();
    }

    public AssistantResponse answer(List<Message> messages, boolean signedIn) {
        Message question = messages.getLast();
        if (question.role() != Role.USER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The last message must be your question");
        }
        if (!enabled()) {
            return new AssistantResponse("The assistant is switched off right now. Please try again later or use Send Feedback.", false);
        }
        // the questions the owner wrote come first: their answers are what the owner wants said
        if (settings != null) {
            var written = AnswerMatcher.find(question.text(), settings.get().answersOrEmpty());
            if (written.isPresent()) {
                return new AssistantResponse(written.get(), false);
            }
        }
        if (usesAi(signedIn)) {
            try {
                String reply = askClaude(messages);
                if (!reply.isBlank()) {
                    return new AssistantResponse(reply, true);
                }
            } catch (AnthropicException e) {
                // the message of the exception comes from the service and holds no chat text
                log.warn("The AI assistant could not answer: {}", e.getMessage());
            }
        }
        return new AssistantResponse(HelpTexts.answer(question.text()), false);
    }

    /** The built-in instructions, then what the admin added. */
    private String systemPrompt() {
        String extra = settings == null ? "" : settings.get().instructions();
        return extra == null || extra.isBlank() ? HelpTexts.SYSTEM_PROMPT
                : HelpTexts.SYSTEM_PROMPT + "\n\nExtra instructions from the owner of the website:\n" + extra;
    }

    /** Empty when Claude declines to answer. */
    private String askClaude(List<Message> messages) {
        var params = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(16000L)
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build())
                // a refused request is retried by the service on another Claude model
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .system(systemPrompt());
        for (Message message : messages) {
            if (message.role() == Role.USER) {
                params.addUserMessage(message.text());
            } else {
                params.addAssistantMessage(message.text());
            }
        }
        BetaMessage response = client.beta().messages().create(params.build());
        if (response.stopReason().map(BetaStopReason.REFUSAL::equals).orElse(false)) {
            return "";
        }
        return response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .collect(Collectors.joining())
                .strip();
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }
}
