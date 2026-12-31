package com.videoplatform.controller;

import com.videoplatform.service.Permissions;
import com.videoplatform.service.SiteContentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Site content")
public class PermissionsController {

    /** can: what the caller may do, by action. guestAccounts: whether visitors get a guest account. */
    public record MyPermissions(Map<String, Boolean> can, boolean guestAccounts) {
    }

    private final Permissions permissions;
    private final SiteContentService site;

    PermissionsController(Permissions permissions, SiteContentService site) {
        this.permissions = permissions;
        this.site = site;
    }

    @GetMapping("/api/permissions")
    @Operation(summary = "What the caller may do, for the website to show or hide its buttons; public",
            description = "A visitor without a token is a guest. The server decides on its own for each request.")
    public MyPermissions mine(@AuthenticationPrincipal Jwt jwt) {
        Long userId = jwt == null ? null : Long.valueOf(jwt.getSubject());
        Map<String, Boolean> can = new LinkedHashMap<>(permissions.forCaller(userId));
        // an admin can also close all uploads at once
        can.put("UPLOAD", can.get("UPLOAD") && site.switches().uploadsAreOpen());
        return new MyPermissions(can, permissions.guestsMayAct());
    }
}
