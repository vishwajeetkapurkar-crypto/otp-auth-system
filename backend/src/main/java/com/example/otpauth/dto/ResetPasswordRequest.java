package com.example.otpauth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Challenge ID is required.")
        String challengeId,

        @NotBlank(message = "OTP code is required.")
        @Pattern(regexp = "^\\d{6}$", message = "OTP must be a 6-digit number.")
        String otp,

        @NotBlank(message = "New password is required.")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must contain uppercase, lowercase, and at least one number."
        )
        String newPassword,

        @NotBlank(message = "Please confirm your new password.")
        String confirmPassword
) {
}
