package com.videoplatform.controller;

import com.videoplatform.service.AnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Site content")
public class AnnouncementController {

    private final AnnouncementService announcements;

    AnnouncementController(AnnouncementService announcements) {
        this.announcements = announcements;
    }

    @GetMapping("/api/announcements")
    @Operation(summary = "The active announcements (a banner) and notifications (for the bell), public")
    public Map<String, Object> active() {
        return announcements.active();
    }
}
