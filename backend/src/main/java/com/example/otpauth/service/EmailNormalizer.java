package com.example.otpauth.service;

import com.example.otpauth.exception.AuthException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class EmailNormalizer {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    public String normalizeAndValidate(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", "Email address is required.");
        }
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", "Please enter a valid email address.");
        }
        return normalized;
    }

    public String mask(String normalizedEmail) {
        int at = normalizedEmail.indexOf('@');
        if (at <= 1) {
            return "***" + normalizedEmail.substring(Math.max(0, at));
        }
        return normalizedEmail.charAt(0) + "***" + normalizedEmail.substring(at);
    }
}
