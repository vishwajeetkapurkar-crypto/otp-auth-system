package com.example.otpauth.sender;

import com.example.otpauth.domain.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class OtpDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OtpDispatcher.class);

    private final OtpSender otpSender;

    public OtpDispatcher(OtpSender otpSender) {
        this.otpSender = otpSender;
    }

    @Async("otpDispatchExecutor")
    public void dispatchAsync(String email, String otpCode, long expirySeconds, OtpPurpose purpose) {
        try {
            otpSender.send(email, otpCode, expirySeconds, purpose);
        } catch (Exception ex) {
            log.error("Failed to dispatch {} OTP email to {}: {}", purpose, email, ex.getMessage());
        }
    }
}
