package com.example.otpauth.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "otp_challenges",
    indexes = {
        @Index(name = "idx_otp_email_purpose_created", columnList = "email, purpose, created_at"),
        @Index(name = "idx_otp_requester_ip", columnList = "requester_ip, created_at"),
        @Index(name = "idx_otp_expires_consumed", columnList = "expires_at, consumed")
    }
)
public class OtpChallenge {

    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(length = 32, nullable = false)
    private OtpPurpose purpose;

    @Column(length = 255, nullable = false)
    private String email;

    @Column(name = "pending_password_hash", length = 255)
    private String pendingPasswordHash;

    @Column(name = "otp_hash", length = 128, nullable = false)
    private String otpHash;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "resend_count", nullable = false)
    private int resendCount;

    @Column(name = "last_sent_at", nullable = false)
    private Instant lastSentAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean consumed;

    @Column(name = "requester_ip", length = 64)
    private String requesterIp;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OtpChallenge() {
    }

    public OtpChallenge(
            OtpPurpose purpose,
            String email,
            String pendingPasswordHash,
            String otpHash,
            int maxAttempts,
            Instant expiresAt,
            String requesterIp,
            Instant now
    ) {
        this.id = UUID.randomUUID().toString();
        this.purpose = purpose;
        this.email = email;
        this.pendingPasswordHash = pendingPasswordHash;
        this.otpHash = otpHash;
        this.attempts = 0;
        this.maxAttempts = maxAttempts;
        this.resendCount = 0;
        this.lastSentAt = now;
        this.expiresAt = expiresAt;
        this.consumed = false;
        this.requesterIp = requesterIp;
        this.createdAt = now;
    }

    public void incrementAttempts() {
        this.attempts++;
    }

    public void rotateOtp(String newOtpHash, Instant newLastSentAt, Instant newExpiresAt) {
        this.otpHash = newOtpHash;
        this.attempts = 0;
        this.resendCount++;
        this.lastSentAt = newLastSentAt;
        this.expiresAt = newExpiresAt;
    }

    public void markConsumed() {
        this.consumed = true;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(this.expiresAt);
    }

    public String getId() {
        return id;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public String getEmail() {
        return email;
    }

    public String getPendingPasswordHash() {
        return pendingPasswordHash;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public int getAttempts() {
        return attempts;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public int getResendCount() {
        return resendCount;
    }

    public Instant getLastSentAt() {
        return lastSentAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isConsumed() {
        return consumed;
    }

    public String getRequesterIp() {
        return requesterIp;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
