package com.example.otpauth.dto;

import jakarta.validation.constraints.NotBlank;

public record ResendOtpRequest(
        @NotBlank(message = "Challenge ID is required.")
        String challengeId
) {
}
