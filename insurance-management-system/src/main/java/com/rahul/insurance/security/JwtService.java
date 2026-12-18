package com.rahul.insurance.security;

import com.rahul.insurance.config.AppProperties;
import com.rahul.insurance.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

/**
 * Creates and checks signed JWTs (HMAC-SHA256).
 * The token holds only the user id and role, never personal data or passwords.
 */
@Service
@Slf4j
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final long expiryMinutes;
    private final String issuer;

    public JwtService(AppProperties props) {
        this.expiryMinutes = props.jwt().expiryMinutes();
        this.issuer = props.jwt().issuer();
        String secret = props.jwt().secret();
        if (secret == null || secret.isBlank()) {
            // Local development only: a random key means tokens stop working on restart.
            byte[] random = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(random);
            this.key = Keys.hmacShaKeyFor(random);
            log.warn("JWT_SECRET is not set. Using a random key; set JWT_SECRET (32+ characters) in production.");
        } else {
            byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < MIN_SECRET_BYTES) {
                throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " characters long");
            }
            this.key = Keys.hmacShaKeyFor(bytes);
        }
    }

    public String createToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(String.valueOf(user.getId()))
            .issuer(issuer)
            .claim("role", user.getRole().name())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(expiryMinutes, ChronoUnit.MINUTES)))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    public long getExpirySeconds() {
        return expiryMinutes * 60;
    }

    /** Returns the user id if the token is valid, signed by us and not expired. */
    public Optional<Long> validateAndGetUserId(String token) {
        try {
            Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
            return Optional.of(Long.parseLong(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Rejected JWT: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
