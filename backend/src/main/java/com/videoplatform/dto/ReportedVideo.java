package com.videoplatform.dto;

import java.time.Instant;
import java.util.List;

/** A video with the reports an admin has not dealt with yet. */
public record ReportedVideo(VideoResponse video, List<Report> reports) {

    public record Report(ReportReason reason, String details, String reporterName, Instant createdAt) {
    }
}
