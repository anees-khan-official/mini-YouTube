package com.videoplatform.dto;

import jakarta.validation.constraints.*;

public record ReportRequest(@NotNull ReportReason reason, @Size(max = 500) String details) {
}
