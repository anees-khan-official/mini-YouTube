package com.videoplatform.controller;

import com.videoplatform.dto.AssistantRequest;
import com.videoplatform.dto.AssistantResponse;
import com.videoplatform.dto.AssistantStatus;
import com.videoplatform.service.AssistantService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Help with using the site. Guests are answered from the built-in help texts. */
@RestController
@RequestMapping("/api/assistant")
@Tag(name = "Assistant")
@SecurityRequirement(name = "bearer")
public class AssistantController {

    private final AssistantService assistant;

    AssistantController(AssistantService assistant) {
        this.assistant = assistant;
    }

    @GetMapping
    public AssistantStatus status(@AuthenticationPrincipal Jwt jwt) {
        return new AssistantStatus(assistant.usesAi(jwt != null));
    }

    @PostMapping
    public AssistantResponse ask(@Valid @RequestBody AssistantRequest request, @AuthenticationPrincipal Jwt jwt) {
        return assistant.answer(request.messages(), jwt != null);
    }
}
