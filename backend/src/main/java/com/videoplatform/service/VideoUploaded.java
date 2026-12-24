package com.videoplatform.service;

/** Published when a saved video needs processing: after an upload, or on request. */
public record VideoUploaded(Long videoId) {
}
