package com.example.otpauth.controller;

import com.example.otpauth.dto.*;
import com.example.otpauth.security.UserPrincipal;
import com.example.otpauth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @PostMapping("/auth/signup/request-otp")
    public ResponseEntity<RequestOtpResponse> requestSignupOtp(
            @Valid @RequestBody RequestOtpRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(authService.requestSignupOtp(request, extractClientIp(servletRequest)));
    }

    @PostMapping("/auth/signup/resend-otp")
    public ResponseEntity<RequestOtpResponse> resendSignupOtp(
            @Valid @RequestBody ResendOtpRequest request
    ) {
        return ResponseEntity.ok(authService.resendSignupOtp(request));
    }

    @PostMapping("/auth/signup/verify-otp")
    public ResponseEntity<AuthResponse> verifySignupOtp(
            @Valid @RequestBody VerifyOtpRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.verifySignupOtp(request));
    }

    @PostMapping("/auth/password-reset/request-otp")
    public ResponseEntity<RequestOtpResponse> requestPasswordResetOtp(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(authService.requestPasswordResetOtp(request, extractClientIp(servletRequest)));
    }

    @PostMapping("/auth/password-reset/resend-otp")
    public ResponseEntity<RequestOtpResponse> resendPasswordResetOtp(
            @Valid @RequestBody ResendOtpRequest request
    ) {
        return ResponseEntity.ok(authService.resendPasswordResetOtp(request));
    }

    @PostMapping("/auth/password-reset/confirm")
    public ResponseEntity<Map<String, String>> confirmPasswordReset(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        authService.confirmPasswordReset(request);
        return ResponseEntity.ok(Map.of(
                "message", "Password updated successfully. Please sign in with your new password."
        ));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/auth/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal.userId()));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
