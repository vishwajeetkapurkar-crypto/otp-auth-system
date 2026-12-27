package com.example.otpauth.service;

import com.example.otpauth.config.AppProperties;
import com.example.otpauth.domain.OtpChallenge;
import com.example.otpauth.domain.OtpPurpose;
import com.example.otpauth.domain.User;
import com.example.otpauth.dto.*;
import com.example.otpauth.exception.AuthException;
import com.example.otpauth.repository.OtpChallengeRepository;
import com.example.otpauth.repository.UserRepository;
import com.example.otpauth.security.JwtService;
import com.example.otpauth.sender.OtpDispatcher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OtpChallengeRepository challengeRepository;
    private final EmailNormalizer emailNormalizer;
    private final OtpCryptoService otpCryptoService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OtpDispatcher otpDispatcher;
    private final AppProperties.Otp otpProps;

    public AuthService(
            UserRepository userRepository,
            OtpChallengeRepository challengeRepository,
            EmailNormalizer emailNormalizer,
            OtpCryptoService otpCryptoService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            OtpDispatcher otpDispatcher,
            AppProperties properties
    ) {
        this.userRepository = userRepository;
        this.challengeRepository = challengeRepository;
        this.emailNormalizer = emailNormalizer;
        this.otpCryptoService = otpCryptoService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.otpDispatcher = otpDispatcher;
        this.otpProps = properties.getOtp();
    }

    @Transactional
    public RequestOtpResponse requestSignupOtp(RequestOtpRequest request, String clientIp) {
        ensurePasswordsMatch(request.password(), request.confirmPassword());

        String email = emailNormalizer.normalizeAndValidate(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new AuthException(
                    HttpStatus.CONFLICT,
                    "ACCOUNT_EXISTS",
                    "An account with this email already exists."
            );
        }

        String passwordHash = passwordEncoder.encode(request.password());
        OtpChallenge challenge = issueChallenge(OtpPurpose.SIGNUP, email, passwordHash, clientIp);
        String masked = emailNormalizer.mask(email);

        return new RequestOtpResponse(
                challenge.getId(),
                masked,
                otpProps.getExpirySeconds(),
                otpProps.getResendCooldownSeconds(),
                otpProps.getMaxAttempts(),
                "Verification code sent to " + masked
        );
    }

    @Transactional
    public RequestOtpResponse resendSignupOtp(ResendOtpRequest request) {
        return resendChallengeOtp(request.challengeId(), OtpPurpose.SIGNUP);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public AuthResponse verifySignupOtp(VerifyOtpRequest request) {
        OtpChallenge challenge = verifyAndConsumeChallenge(request.challengeId(), request.otp(), OtpPurpose.SIGNUP);

        if (userRepository.existsByEmail(challenge.getEmail())) {
            throw new AuthException(
                    HttpStatus.CONFLICT,
                    "ACCOUNT_EXISTS",
                    "An account with this email already exists."
            );
        }

        User user = new User(challenge.getEmail(), challenge.getPendingPasswordHash());
        userRepository.save(user);

        String token = jwtService.generateToken(user);
        return AuthResponse.bearer(token, jwtService.getExpirationSeconds(), UserResponse.from(user));
    }

    @Transactional
    public RequestOtpResponse requestPasswordResetOtp(ForgotPasswordRequest request, String clientIp) {
        String email = emailNormalizer.normalizeAndValidate(request.email());
        Instant now = Instant.now();
        enforceIpRateLimit(clientIp, now);

        String masked = emailNormalizer.mask(email);
        String genericMessage = "If an account exists for " + masked + ", a password reset code has been sent.";

        // Return a generic response when email is not registered to prevent account enumeration.
        if (!userRepository.existsByEmail(email)) {
            return new RequestOtpResponse(
                    UUID.randomUUID().toString(),
                    masked,
                    otpProps.getExpirySeconds(),
                    otpProps.getResendCooldownSeconds(),
                    otpProps.getMaxAttempts(),
                    genericMessage
            );
        }

        OtpChallenge challenge = issueChallenge(OtpPurpose.PASSWORD_RESET, email, null, clientIp);
        return new RequestOtpResponse(
                challenge.getId(),
                masked,
                otpProps.getExpirySeconds(),
                otpProps.getResendCooldownSeconds(),
                otpProps.getMaxAttempts(),
                genericMessage
        );
    }

    @Transactional
    public RequestOtpResponse resendPasswordResetOtp(ResendOtpRequest request) {
        Optional<OtpChallenge> existing = challengeRepository.findByIdForUpdate(request.challengeId());
        if (existing.isEmpty() || existing.get().getPurpose() != OtpPurpose.PASSWORD_RESET) {
            // Keep response generic to avoid confirming whether an account exists.
            return new RequestOtpResponse(
                    request.challengeId(),
                    "your email",
                    otpProps.getExpirySeconds(),
                    otpProps.getResendCooldownSeconds(),
                    otpProps.getMaxAttempts(),
                    "If an account exists for that email, a new reset code has been sent."
            );
        }
        return resendChallengeOtp(request.challengeId(), OtpPurpose.PASSWORD_RESET);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public void confirmPasswordReset(ResetPasswordRequest request) {
        ensurePasswordsMatch(request.newPassword(), request.confirmPassword());

        OtpChallenge challenge = verifyAndConsumeChallenge(
                request.challengeId(),
                request.otp(),
                OtpPurpose.PASSWORD_RESET
        );

        User user = userRepository.findByEmail(challenge.getEmail())
                .orElseThrow(() -> new AuthException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_OR_EXPIRED_OTP",
                        "Invalid or expired verification code."
                ));

        user.changePassword(passwordEncoder.encode(request.newPassword()));
        challengeRepository.invalidateActiveChallenges(challenge.getEmail(), OtpPurpose.PASSWORD_RESET);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = emailNormalizer.normalizeAndValidate(request.email());

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS",
                        "Invalid email or password."
                ));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS",
                    "Invalid email or password."
            );
        }

        String token = jwtService.generateToken(user);
        return AuthResponse.bearer(token, jwtService.getExpirationSeconds(), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND,
                        "USER_NOT_FOUND",
                        "User not found."
                ));
        return UserResponse.from(user);
    }

    private void ensurePasswordsMatch(String password, String confirmPassword) {
        if (!password.equals(confirmPassword)) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "PASSWORD_MISMATCH",
                    "Password and confirm password do not match."
            );
        }
    }

    private void enforceIpRateLimit(String clientIp, Instant now) {
        if (clientIp != null && !clientIp.isBlank()) {
            Instant oneHourAgo = now.minus(Duration.ofHours(1));
            long ipCount = challengeRepository.countByRequesterIpAndCreatedAtAfter(clientIp, oneHourAgo);
            if (ipCount >= otpProps.getMaxRequestsPerIpPerHour()) {
                throw new AuthException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "IP_RATE_LIMITED",
                        "Too many OTP requests from this network. Please try again later."
                );
            }
        }
    }

    private OtpChallenge issueChallenge(OtpPurpose purpose, String email, String pendingPasswordHash, String clientIp) {
        Instant now = Instant.now();
        Instant oneHourAgo = now.minus(Duration.ofHours(1));

        long emailCount = challengeRepository.countByEmailAndPurposeAndCreatedAtAfter(email, purpose, oneHourAgo);
        if (emailCount >= otpProps.getMaxRequestsPerEmailPerHour()) {
            throw new AuthException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMITED",
                    "Too many OTP requests for this email. Please try again later."
            );
        }

        enforceIpRateLimit(clientIp, now);

        Optional<OtpChallenge> latest = challengeRepository
                .findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, purpose);
        if (latest.isPresent()) {
            long elapsed = Duration.between(latest.get().getLastSentAt(), now).getSeconds();
            if (elapsed < otpProps.getResendCooldownSeconds()) {
                long wait = otpProps.getResendCooldownSeconds() - elapsed;
                throw new AuthException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "COOLDOWN_ACTIVE",
                        "Please wait " + wait + " seconds before requesting another OTP."
                );
            }
        }

        challengeRepository.invalidateActiveChallenges(email, purpose);

        String otpCode = otpCryptoService.generateOtp();
        String otpHash = otpCryptoService.hashOtp(purpose, email, otpCode);
        Instant expiresAt = now.plusSeconds(otpProps.getExpirySeconds());

        OtpChallenge challenge = new OtpChallenge(
                purpose,
                email,
                pendingPasswordHash,
                otpHash,
                otpProps.getMaxAttempts(),
                expiresAt,
                clientIp,
                now
        );
        challengeRepository.save(challenge);

        dispatchAfterCommit(email, otpCode, otpProps.getExpirySeconds(), purpose);
        return challenge;
    }

    private RequestOtpResponse resendChallengeOtp(String challengeId, OtpPurpose expectedPurpose) {
        OtpChallenge challenge = challengeRepository.findByIdForUpdate(challengeId)
                .filter(c -> c.getPurpose() == expectedPurpose)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND,
                        "CHALLENGE_NOT_FOUND",
                        "Verification session not found. Please start again."
                ));

        if (challenge.isConsumed()) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "CHALLENGE_CONSUMED",
                    "This verification session is no longer active. Please start again."
            );
        }

        if (challenge.getResendCount() >= otpProps.getMaxResends()) {
            challenge.markConsumed();
            throw new AuthException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "MAX_RESENDS_EXCEEDED",
                    "Maximum resend limit reached. Please start again."
            );
        }

        Instant now = Instant.now();
        long elapsed = Duration.between(challenge.getLastSentAt(), now).getSeconds();
        if (elapsed < otpProps.getResendCooldownSeconds()) {
            long wait = otpProps.getResendCooldownSeconds() - elapsed;
            throw new AuthException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "COOLDOWN_ACTIVE",
                    "Please wait " + wait + " seconds before requesting a new code."
            );
        }

        String newOtp = otpCryptoService.generateOtp();
        String newHash = otpCryptoService.hashOtp(expectedPurpose, challenge.getEmail(), newOtp);
        Instant newExpiry = now.plusSeconds(otpProps.getExpirySeconds());

        challenge.rotateOtp(newHash, now, newExpiry);
        dispatchAfterCommit(challenge.getEmail(), newOtp, otpProps.getExpirySeconds(), expectedPurpose);

        String masked = emailNormalizer.mask(challenge.getEmail());
        return new RequestOtpResponse(
                challenge.getId(),
                masked,
                otpProps.getExpirySeconds(),
                otpProps.getResendCooldownSeconds(),
                otpProps.getMaxAttempts(),
                "A new verification code has been sent to " + masked
        );
    }

    private OtpChallenge verifyAndConsumeChallenge(String challengeId, String candidateOtp, OtpPurpose expectedPurpose) {
        OtpChallenge challenge = challengeRepository.findByIdForUpdate(challengeId)
                .filter(c -> c.getPurpose() == expectedPurpose)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND,
                        "CHALLENGE_NOT_FOUND",
                        expectedPurpose == OtpPurpose.PASSWORD_RESET
                                ? "Invalid or expired verification code."
                                : "Verification session not found. Please start signup again."
                ));

        if (challenge.isConsumed()) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "OTP_ALREADY_USED",
                    "This verification code has already been used or invalidated."
            );
        }

        Instant now = Instant.now();
        if (challenge.isExpired(now)) {
            challenge.markConsumed();
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "OTP_EXPIRED",
                    "This verification code has expired. Please request a new one."
            );
        }

        if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
            challenge.markConsumed();
            throw new AuthException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "MAX_ATTEMPTS_EXCEEDED",
                    "Too many incorrect attempts. Please start again."
            );
        }

        boolean matches = otpCryptoService.verifyOtp(
                expectedPurpose,
                challenge.getEmail(),
                candidateOtp,
                challenge.getOtpHash()
        );

        if (!matches) {
            challenge.incrementAttempts();
            int remaining = challenge.getMaxAttempts() - challenge.getAttempts();
            if (remaining <= 0) {
                challenge.markConsumed();
                throw new AuthException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "MAX_ATTEMPTS_EXCEEDED",
                        "Too many incorrect attempts. This code has been invalidated."
                );
            }
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "OTP_INVALID",
                    "Invalid verification code. " + remaining + " attempt(s) remaining."
            );
        }

        challenge.markConsumed();
        return challenge;
    }

    private void dispatchAfterCommit(String email, String otpCode, long expirySeconds, OtpPurpose purpose) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    otpDispatcher.dispatchAsync(email, otpCode, expirySeconds, purpose);
                }
            });
        } else {
            otpDispatcher.dispatchAsync(email, otpCode, expirySeconds, purpose);
        }
    }
}
