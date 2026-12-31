package com.videoplatform.controller;

import com.videoplatform.dto.SiteContent;
import com.videoplatform.service.SiteContentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Site content")
public class SiteContentController {

    private final SiteContentService content;

    SiteContentController(SiteContentService content) {
        this.content = content;
    }

    @GetMapping("/api/site-content")
    @Operation(summary = "The editable texts of the website (public); null parts use the built-in text")
    public SiteContent get() {
        return content.get();
    }

    @PutMapping("/api/admin/site-content")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Save the editable texts; every visitor sees them (admin only)")
    public SiteContent save(@Valid @RequestBody SiteContent body, @AuthenticationPrincipal Jwt jwt) {
        return content.save(body, Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/api/admin/permissions")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Save the Roles & Permissions table: keys like COMMENT.USER, true or false (admins only)")
    public SiteContent savePermissions(@RequestBody java.util.Map<String, Boolean> body,
            @AuthenticationPrincipal Jwt jwt) {
        return content.savePermissions(body, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/api/admin/permissions")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Every cell of the Roles & Permissions table as it counts now (admins only)")
    public java.util.Map<String, Boolean> permissionTable(@AuthenticationPrincipal Jwt jwt) {
        return content.permissionTable(Long.valueOf(jwt.getSubject()));
    }

    public record Allowed(boolean allowed) {
    }

    @PutMapping("/api/admin/permissions/{key}")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Switch one cell of the table, like COMMENT.USER (admins only)")
    public java.util.Map<String, Boolean> setPermission(@PathVariable String key, @RequestBody Allowed body,
            @AuthenticationPrincipal Jwt jwt) {
        return content.setPermission(key, body.allowed(), Long.valueOf(jwt.getSubject()));
    }

    @DeleteMapping("/api/admin/site-content")
    @SecurityRequirement(name = "bearer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Go back to the built-in texts (admin only)")
    public void reset(@AuthenticationPrincipal Jwt jwt) {
        content.reset(Long.valueOf(jwt.getSubject()));
    }
}
