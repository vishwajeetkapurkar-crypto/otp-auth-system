package com.example.otpauth.sender;

import com.example.otpauth.domain.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.email.provider", havingValue = "console", matchIfMissing = true)
public class ConsoleEmailOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(ConsoleEmailOtpSender.class);

    @Override
    public void send(String email, String otpCode, long expirySeconds, OtpPurpose purpose) {
        log.info(
                "\n==========================================\n" +
                "[DEV EMAIL OTP - {}] To: {}\n" +
                "Code: {} (valid for {} minutes)\n" +
                "==========================================",
                purpose, email, otpCode, expirySeconds / 60
        );
    }
}
