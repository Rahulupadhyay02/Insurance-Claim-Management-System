package com.rahul.insurance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * App settings read from application.properties / environment variables.
 * Nothing secret is hard-coded: secrets come from the environment.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Security security, Seed seed, Upload upload) {

    public record Jwt(String secret, long expiryMinutes, String issuer) {}

    public record Cors(List<String> allowedOrigins) {}

    /** Login protection: rate limit per IP, and lockout per account. */
    public record Security(int loginAttemptsPerMinute, int maxFailedLogins, int lockoutMinutes) {}

    /** Bootstrap admin account and optional demo data. */
    public record Seed(String adminEmail, String adminPassword, boolean demoData) {}

    public record Upload(long maxFileBytes, int maxFilesPerClaim) {}
}
