package com.example.otpauth.service;

import com.example.otpauth.config.AppProperties;
import com.example.otpauth.domain.OtpPurpose;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OtpCryptoServiceTest {

    private OtpCryptoService createService() {
        AppProperties props = new AppProperties();
        props.getOtp().setHmacSecret("unit-test-hmac-secret-key-at-least-32-bytes-long!");
        props.getOtp().setLength(6);
        return new OtpCryptoService(props);
    }

    @Test
    void generatesSixDigitNumericOtp() {
        OtpCryptoService service = createService();
        for (int i = 0; i < 50; i++) {
            String otp = service.generateOtp();
            assertTrue(otp.matches("^\\d{6}$"), "Expected 6 digits but got: " + otp);
        }
    }

    @Test
    void hashIsBoundToPurposeAndEmail() {
        OtpCryptoService service = createService();
        String hash = service.hashOtp(OtpPurpose.SIGNUP, "alice@example.com", "123456");

        assertTrue(service.verifyOtp(OtpPurpose.SIGNUP, "alice@example.com", "123456", hash));
        assertFalse(service.verifyOtp(OtpPurpose.PASSWORD_RESET, "alice@example.com", "123456", hash));
        assertFalse(service.verifyOtp(OtpPurpose.SIGNUP, "alice@example.com", "654321", hash));
        assertFalse(service.verifyOtp(OtpPurpose.SIGNUP, "bob@example.com", "123456", hash));
    }

    @Test
    void rejectsShortSecret() {
        AppProperties props = new AppProperties();
        props.getOtp().setHmacSecret("too-short");
        assertThrows(IllegalStateException.class, () -> new OtpCryptoService(props));
    }
}
