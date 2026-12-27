package com.example.otpauth.service;

import com.example.otpauth.config.AppProperties;
import com.example.otpauth.repository.OtpChallengeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Component
public class OtpCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(OtpCleanupScheduler.class);

    private final OtpChallengeRepository challengeRepository;
    private final int retentionHours;

    public OtpCleanupScheduler(OtpChallengeRepository challengeRepository, AppProperties properties) {
        this.challengeRepository = challengeRepository;
        this.retentionHours = properties.getOtp().getCleanupRetentionHours();
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void purgeExpiredChallenges() {
        Instant cutoff = Instant.now().minus(Duration.ofHours(retentionHours));
        int deleted = challengeRepository.deleteOldChallenges(cutoff);
        if (deleted > 0) {
            log.info("Purged {} expired/consumed OTP challenge records older than {}", deleted, cutoff);
        }
    }
}
