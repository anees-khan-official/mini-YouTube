package com.videoplatform.dto;

import com.videoplatform.entity.ProcessingStatus;
import com.videoplatform.entity.StreamingStatus;

public record UploadStatusResponse(Long videoId, ProcessingStatus processingStatus,
        StreamingStatus streamingStatus) {
}
