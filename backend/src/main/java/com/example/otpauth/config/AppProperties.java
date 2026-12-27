package com.example.otpauth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private Otp otp = new Otp();
    private Email email = new Email();

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Otp getOtp() {
        return otp;
    }

    public void setOtp(Otp otp) {
        this.otp = otp;
    }

    public Email getEmail() {
        return email;
    }

    public void setEmail(Email email) {
        this.email = email;
    }

    public static class Cors {
        private String allowedOrigins = "http://localhost:5173";

        public String getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(String allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }

        public List<String> getAllowedOriginsList() {
            return Arrays.stream(allowedOrigins.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
    }

    public static class Jwt {
        private String secret;
        private long expirationSeconds = 3600;
        private String issuer = "otp-auth-system";

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationSeconds() {
            return expirationSeconds;
        }

        public void setExpirationSeconds(long expirationSeconds) {
            this.expirationSeconds = expirationSeconds;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }
    }

    public static class Otp {
        private String hmacSecret;
        private int length = 6;
        private long expirySeconds = 300;
        private int maxAttempts = 5;
        private long resendCooldownSeconds = 60;
        private int maxResends = 3;
        private int maxRequestsPerEmailPerHour = 5;
        private int maxRequestsPerIpPerHour = 20;
        private int cleanupRetentionHours = 24;

        public String getHmacSecret() {
            return hmacSecret;
        }

        public void setHmacSecret(String hmacSecret) {
            this.hmacSecret = hmacSecret;
        }

        public int getLength() {
            return length;
        }

        public void setLength(int length) {
            this.length = length;
        }

        public long getExpirySeconds() {
            return expirySeconds;
        }

        public void setExpirySeconds(long expirySeconds) {
            this.expirySeconds = expirySeconds;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public long getResendCooldownSeconds() {
            return resendCooldownSeconds;
        }

        public void setResendCooldownSeconds(long resendCooldownSeconds) {
            this.resendCooldownSeconds = resendCooldownSeconds;
        }

        public int getMaxResends() {
            return maxResends;
        }

        public void setMaxResends(int maxResends) {
            this.maxResends = maxResends;
        }

        public int getMaxRequestsPerEmailPerHour() {
            return maxRequestsPerEmailPerHour;
        }

        public void setMaxRequestsPerEmailPerHour(int maxRequestsPerEmailPerHour) {
            this.maxRequestsPerEmailPerHour = maxRequestsPerEmailPerHour;
        }

        public int getMaxRequestsPerIpPerHour() {
            return maxRequestsPerIpPerHour;
        }

        public void setMaxRequestsPerIpPerHour(int maxRequestsPerIpPerHour) {
            this.maxRequestsPerIpPerHour = maxRequestsPerIpPerHour;
        }

        public int getCleanupRetentionHours() {
            return cleanupRetentionHours;
        }

        public void setCleanupRetentionHours(int cleanupRetentionHours) {
            this.cleanupRetentionHours = cleanupRetentionHours;
        }
    }

    public static class Email {
        private String provider = "console";
        private String from = "no-reply@example.com";

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }
    }
}
