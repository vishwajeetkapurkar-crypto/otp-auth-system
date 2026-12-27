package com.example.otpauth.service;

import com.example.otpauth.exception.AuthException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmailNormalizerTest {

    private final EmailNormalizer normalizer = new EmailNormalizer();

    @Test
    void normalizesAndMasksEmail() {
        String normalized = normalizer.normalizeAndValidate("  Alice.Doe@Example.COM ");
        assertEquals("alice.doe@example.com", normalized);
        assertEquals("a***@example.com", normalizer.mask(normalized));
    }

    @Test
    void rejectsInvalidOrBlankEmail() {
        assertThrows(AuthException.class, () -> normalizer.normalizeAndValidate("not-an-email"));
        assertThrows(AuthException.class, () -> normalizer.normalizeAndValidate("   "));
    }
}
