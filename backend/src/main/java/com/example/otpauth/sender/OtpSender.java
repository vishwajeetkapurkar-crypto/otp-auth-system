package com.example.otpauth.sender;

import com.example.otpauth.domain.OtpPurpose;

public interface OtpSender {

    void send(String email, String otpCode, long expirySeconds, OtpPurpose purpose);
}
