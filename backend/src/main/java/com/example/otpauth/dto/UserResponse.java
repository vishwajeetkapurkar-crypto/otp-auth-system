package com.example.otpauth.dto;

import com.example.otpauth.domain.User;

import java.time.Instant;

public record UserResponse(
        String id,
        String email,
        boolean verified,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.isVerified(),
                user.getCreatedAt()
        );
    }
}
