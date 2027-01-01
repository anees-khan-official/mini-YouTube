package com.videoplatform.controller;

import com.videoplatform.dto.SiteContent;
import com.videoplatform.service.SiteContentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Site content")
public class SiteContentController {

    private static final String DEFAULT_NAME = "Vistora";

    private final SiteContentService content;

    SiteContentController(SiteContentService content) {
        this.content = content;
    }

    @GetMapping("/api/site-content")
    @Operation(summary = "The editable texts of the website (public); null parts use the built-in text")
    public SiteContent get() {
        return content.get();
    }

    /**
     * The "Install app" description of the website. It is made here and not kept as a file so that
     * the app is installed under the name the admin has set now, and not under an old one.
     */
    @GetMapping(value = "/api/manifest.webmanifest", produces = "application/manifest+json")
    @Operation(summary = "The web app manifest, named after the current website name (public)")
    public ResponseEntity<Map<String, Object>> manifest() {
        String saved = content.get().siteName();
        String name = saved == null || saved.isBlank() ? DEFAULT_NAME : saved.strip();
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("name", name);
        // the name under the icon is short; it has room for about 12 letters
        manifest.put("short_name", name.length() <= 12 ? name : name.substring(0, 12).strip());
        manifest.put("id", "/");
        manifest.put("description", "Upload, share and watch videos.");
        manifest.put("start_url", "/");
        manifest.put("scope", "/");
        manifest.put("display", "standalone");
        manifest.put("background_color", "#050505");
        manifest.put("theme_color", "#050505");
        manifest.put("icons", List.of(
                Map.of("src", "/icons/icon-192.png", "sizes", "192x192", "type", "image/png"),
                Map.of("src", "/icons/icon-512.png", "sizes", "512x512", "type", "image/png"),
                Map.of("src", "/icons/maskable-512.png", "sizes", "512x512", "type", "image/png", "purpose", "maskable")));
        // never kept: a change of the name must reach the next person who installs
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).body(manifest);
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
