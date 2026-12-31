package com.videoplatform.controller;

import com.videoplatform.dto.AdminRequests.*;
import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.VideoUpdateRequest;
import com.videoplatform.service.AdminService;
import com.videoplatform.service.Admins;
import com.videoplatform.service.AnnouncementService;
import com.videoplatform.service.AssistantService;
import com.videoplatform.service.AssistantSettings;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** The admin panel's data and actions. Every method is for admins only; the service checks the role. */
@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearer")
@Tag(name = "Admin panel")
public class AdminController {

    private final Admins admins;
    private final AdminService admin;
    private final AnnouncementService announcements;
    private final AssistantSettings assistant;
    private final AssistantService assistantService;

    AdminController(Admins admins, AdminService admin, AnnouncementService announcements, AssistantSettings assistant,
            AssistantService assistantService) {
        this.admins = admins;
        this.admin = admin;
        this.announcements = announcements;
        this.assistant = assistant;
        this.assistantService = assistantService;
    }

    @GetMapping("/powers")
    @Operation(summary = "The parts of the admin panel the signed-in account may use")
    public List<String> powers(@AuthenticationPrincipal Jwt jwt) {
        return admins.powers(id(jwt));
    }

    // ---- overview and analytics

    @GetMapping("/stats")
    @Operation(summary = "Totals for the dashboard")
    public Map<String, Object> stats(@AuthenticationPrincipal Jwt jwt) {
        return admin.stats(id(jwt));
    }

    @GetMapping("/series")
    @Operation(summary = "Views, uploads and sign-ups for each of the last days")
    public Map<String, Object> series(@RequestParam(defaultValue = "30") int days, @AuthenticationPrincipal Jwt jwt) {
        return admin.series(id(jwt), days);
    }

    @GetMapping("/video-views")
    @Operation(summary = "Videos by their views in the last days")
    public PageResponse<Map<String, Object>> videoViews(@RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "") String query, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal Jwt jwt) {
        return admin.videoViews(id(jwt), days, query, page, size);
    }

    @GetMapping("/report-stats")
    @Operation(summary = "Reports by reason and the most reported videos")
    public Map<String, Object> reportStats(@AuthenticationPrincipal Jwt jwt) {
        return admin.reportStats(id(jwt));
    }

    // ---- videos, comments, playlists, categories

    @GetMapping("/videos")
    @Operation(summary = "All videos")
    public PageResponse<Map<String, Object>> videos(@RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "") String category, @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.videos(id(jwt), query, category, page);
    }

    @PutMapping("/videos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change the title, description or category of any video")
    public void updateVideo(@PathVariable Long id, @Valid @RequestBody VideoUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        admin.updateVideo(id(jwt), id, request);
    }

    @DeleteMapping("/videos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete any video")
    public void deleteVideo(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        admin.deleteVideo(id(jwt), id);
    }

    @GetMapping("/comments")
    @Operation(summary = "All comments")
    public PageResponse<Map<String, Object>> comments(@RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal Jwt jwt) {
        return admin.comments(id(jwt), query, page);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete any comment")
    public void deleteComment(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        admin.deleteComment(id(jwt), id);
    }

    @GetMapping("/playlists")
    @Operation(summary = "All playlists")
    public PageResponse<Map<String, Object>> playlists(@RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal Jwt jwt) {
        return admin.playlists(id(jwt), query, page);
    }

    @DeleteMapping("/playlists/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete any playlist")
    public void deletePlaylist(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        admin.deletePlaylist(id(jwt), id);
    }

    @GetMapping("/categories")
    @Operation(summary = "How many videos each category holds")
    public List<Map<String, Object>> categories(@AuthenticationPrincipal Jwt jwt) {
        return admin.categoryCounts(id(jwt));
    }

    // ---- users

    @GetMapping("/users")
    @Operation(summary = "Users; filter is all, active, blocked or admins")
    public PageResponse<Map<String, Object>> users(@RequestParam(defaultValue = "all") String filter,
            @RequestParam(defaultValue = "") String query, @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.users(id(jwt), filter, query, page);
    }

    @PutMapping("/users/{id}/blocked")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Block or unblock a user")
    public void block(@PathVariable Long id, @RequestBody Blocked body, @AuthenticationPrincipal Jwt jwt) {
        admin.setBlocked(id(jwt), id, body.blocked());
    }

    @PutMapping("/users/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Make a user an admin, or an admin a user")
    public void role(@PathVariable Long id, @Valid @RequestBody RoleChange body, @AuthenticationPrincipal Jwt jwt) {
        admin.setRole(id(jwt), id, body.role());
    }

    @DeleteMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a user with the videos")
    public void deleteUser(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        admin.deleteUser(id(jwt), id);
    }

    // ---- tickets and messages

    @GetMapping("/feedback")
    @Operation(summary = "Tickets (Contact Support, Report a Problem) or messages (kind=tickets or messages)")
    public PageResponse<Map<String, Object>> feedback(@RequestParam(defaultValue = "tickets") String kind,
            @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.feedback(id(jwt), kind, status, page);
    }

    @PutMapping("/feedback/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark a ticket or message OPEN or DONE")
    public void feedbackStatus(@PathVariable Long id, @Valid @RequestBody Status body,
            @AuthenticationPrincipal Jwt jwt) {
        admin.setFeedbackStatus(id(jwt), id, body.status());
    }

    @DeleteMapping("/feedback/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a ticket or message")
    public void deleteFeedback(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        admin.deleteFeedback(id(jwt), id);
    }

    // ---- assistant

    @GetMapping("/assistant")
    @Operation(summary = "The assistant's settings and whether the AI is connected")
    public Map<String, Object> assistant(@AuthenticationPrincipal Jwt jwt) {
        var config = assistant.getForAdmin(id(jwt));
        return Map.of("enabled", config.enabled(), "instructions", config.instructions() == null ? "" : config.instructions(),
                "answers", config.answersOrEmpty(), "aiConnected", assistantService.usesAi(true));
    }

    @PutMapping("/assistant")
    @Operation(summary = "Switch the assistant on or off, and set its questions with answers and its extra instructions")
    public AssistantConfig saveAssistant(@Valid @RequestBody AssistantConfig body, @AuthenticationPrincipal Jwt jwt) {
        return assistant.save(body, id(jwt));
    }

    // ---- announcements and notifications

    @GetMapping("/announcements")
    @Operation(summary = "Announcements (kind=ANNOUNCEMENT) or notifications (kind=NOTIFICATION)")
    public List<Map<String, Object>> announcements(@RequestParam(defaultValue = "ANNOUNCEMENT") String kind,
            @AuthenticationPrincipal Jwt jwt) {
        return announcements.all(id(jwt), kind);
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Post an announcement or send a notification to everyone")
    public void post(@Valid @RequestBody NewAnnouncement body, @AuthenticationPrincipal Jwt jwt) {
        announcements.create(id(jwt), body);
    }

    @PutMapping("/announcements/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Show or hide an announcement or notification")
    public void setActive(@PathVariable Long id, @RequestBody Active body, @AuthenticationPrincipal Jwt jwt) {
        announcements.setActive(id(jwt), id, body.active());
    }

    @DeleteMapping("/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an announcement or notification")
    public void deleteAnnouncement(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        announcements.delete(id(jwt), id);
    }

    // ---- activity log

    @GetMapping("/logs")
    @Operation(summary = "What the admins did")
    public PageResponse<Map<String, Object>> logs(@RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.logs(id(jwt), page);
    }

    private static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
