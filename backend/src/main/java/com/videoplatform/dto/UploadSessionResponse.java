package com.videoplatform.dto;

import java.util.UUID;

/** receivedBytes is where the next chunk must start. */
public record UploadSessionResponse(UUID sessionId, long receivedBytes, long totalSize,
        long maxChunkSize, Long videoId) {
}
