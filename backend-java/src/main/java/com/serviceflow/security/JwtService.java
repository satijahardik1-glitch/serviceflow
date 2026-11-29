package com.serviceflow.security;

import com.serviceflow.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration ttl;

    public JwtService(AppProperties props) {
        try {
            // hash the configured secret so any non-empty secret yields a valid 256-bit HMAC key
            byte[] k = MessageDigest.getInstance("SHA-256").digest(props.secretKey().getBytes(StandardCharsets.UTF_8));
            this.key = Keys.hmacShaKeyFor(k);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        this.ttl = Duration.ofMinutes(props.accessTokenExpireMinutes());
    }

    public String create(long userId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    /** @throws JwtException or IllegalArgumentException when the token is invalid, expired or tampered with */
    public long parseUserId(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        return Long.parseLong(claims.getSubject());
    }
}
