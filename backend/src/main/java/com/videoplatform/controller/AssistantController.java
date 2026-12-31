package com.videoplatform.controller;

import com.videoplatform.dto.AssistantRequest;
import com.videoplatform.dto.AssistantResponse;
import com.videoplatform.dto.AssistantStatus;
import com.videoplatform.service.AssistantService;
import com.videoplatform.service.Permissions;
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
    private final Permissions permissions;

    AssistantController(AssistantService assistant, Permissions permissions) {
        this.assistant = assistant;
        this.permissions = permissions;
    }

    /** The AI is for real accounts: a guest account counts as a guest. */
    private boolean member(Jwt jwt) {
        return jwt != null && permissions.whoIs(Long.valueOf(jwt.getSubject())) != Permissions.Who.GUEST;
    }

    @GetMapping
    public AssistantStatus status(@AuthenticationPrincipal Jwt jwt) {
        return new AssistantStatus(assistant.usesAi(member(jwt)));
    }

    @PostMapping
    public AssistantResponse ask(@Valid @RequestBody AssistantRequest request, @AuthenticationPrincipal Jwt jwt) {
        return assistant.answer(request.messages(), member(jwt));
    }
}
