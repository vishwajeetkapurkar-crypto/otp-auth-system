package com.example.otpauth.sender;

import com.example.otpauth.config.AppProperties;
import com.example.otpauth.domain.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp")
public class SmtpEmailOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailOtpSender.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpEmailOtpSender(JavaMailSender mailSender, AppProperties properties) {
        this.mailSender = mailSender;
        this.fromAddress = properties.getEmail().getFrom();
    }

    @Override
    public void send(String email, String otpCode, long expirySeconds, OtpPurpose purpose) {
        long minutes = Math.max(1, expirySeconds / 60);
        boolean isReset = purpose == OtpPurpose.PASSWORD_RESET;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject(isReset ? "Reset your password — verification code" : "Your verification code");
        message.setText(
                isReset
                        ? "Hello,\n\n"
                        + "We received a request to reset your password.\n"
                        + "Your password reset code is: " + otpCode + "\n\n"
                        + "This code will expire in " + minutes + " minute(s).\n"
                        + "If you did not request a password reset, you can safely ignore this email."
                        : "Hello,\n\n"
                        + "Your one-time verification code is: " + otpCode + "\n\n"
                        + "This code will expire in " + minutes + " minute(s).\n"
                        + "If you did not request this code, you can safely ignore this email."
        );
        mailSender.send(message);
        log.info("Verification email ({}) dispatched via SMTP to {}", purpose, email);
    }
}
