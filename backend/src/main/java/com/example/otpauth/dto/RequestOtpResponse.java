package com.example.otpauth.dto;

public record RequestOtpResponse(
        String challengeId,
        String maskedEmail,
        long expiresInSeconds,
        long resendCooldownSeconds,
        int maxAttempts,
        String message
) {
}
