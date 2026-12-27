package com.example.otpauth.repository;

import com.example.otpauth.domain.OtpChallenge;
import com.example.otpauth.domain.OtpPurpose;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM OtpChallenge c WHERE c.id = :id")
    Optional<OtpChallenge> findByIdForUpdate(@Param("id") String id);

    long countByEmailAndPurposeAndCreatedAtAfter(String email, OtpPurpose purpose, Instant since);

    long countByRequesterIpAndCreatedAtAfter(String requesterIp, Instant since);

    Optional<OtpChallenge> findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(
            String email,
            OtpPurpose purpose
    );

    @Modifying
    @Query("UPDATE OtpChallenge c SET c.consumed = true WHERE c.email = :email AND c.purpose = :purpose AND c.consumed = false")
    int invalidateActiveChallenges(@Param("email") String email, @Param("purpose") OtpPurpose purpose);

    @Modifying
    @Query("DELETE FROM OtpChallenge c WHERE c.expiresAt < :cutoff OR (c.consumed = true AND c.createdAt < :cutoff)")
    int deleteOldChallenges(@Param("cutoff") Instant cutoff);
}
