package com.videoplatform.dto;

/**
 * The same for every address, so it does not tell who has an account. emailConfigured false
 * means this server writes the code to its log instead of sending it.
 */
public record ForgotPasswordResponse(boolean emailConfigured) {
}
