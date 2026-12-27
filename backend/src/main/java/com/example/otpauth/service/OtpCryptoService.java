package com.example.otpauth.service;

import com.example.otpauth.config.AppProperties;
import com.example.otpauth.domain.OtpPurpose;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class OtpCryptoService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final SecureRandom secureRandom = new SecureRandom();
    private final byte[] hmacKey;
    private final int otpLength;

    public OtpCryptoService(AppProperties properties) {
        String secret = properties.getOtp().getHmacSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.otp.hmac-secret must be at least 32 bytes long");
        }
        this.hmacKey = secret.getBytes(StandardCharsets.UTF_8);
        this.otpLength = properties.getOtp().getLength();
    }

    public String generateOtp() {
        int bound = (int) Math.pow(10, otpLength);
        int code = secureRandom.nextInt(bound);
        return String.format("%0" + otpLength + "d", code);
    }

    /**
     * Computes HMAC-SHA256 bound to purpose + email + otp to prevent cross-flow or cross-user replay.
     */
    public String hashOtp(OtpPurpose purpose, String email, String otpCode) {
        String payload = purpose.name() + ":" + email + ":" + otpCode;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(hmacKey, HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to hash OTP", ex);
        }
    }

    public boolean verifyOtp(OtpPurpose purpose, String email, String candidateOtp, String expectedHash) {
        if (candidateOtp == null || expectedHash == null) {
            return false;
        }
        String candidateHash = hashOtp(purpose, email, candidateOtp);
        return MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8)
        );
    }
}
