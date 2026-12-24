package com.videoplatform.dto;

/** viewId and key are only given for a counted play; send them back with the watched time. */
public record ViewCountResponse(long views, Long viewId, String key) {
}
