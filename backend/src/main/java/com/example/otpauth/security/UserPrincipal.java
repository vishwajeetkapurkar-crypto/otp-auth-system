package com.example.otpauth.security;

public record UserPrincipal(
        String userId,
        String email
) {
}
