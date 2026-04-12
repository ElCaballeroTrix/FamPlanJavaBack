package com.sc.famplan.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.WeakKeyException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {
    private final long expiration;
    private final SecretKey secretKey;

    public JwtService(@Value("${security.jwt.secret}") String secret,
                      @Value("${security.jwt.expiration-ms:3600000}") long expiration) {
        this.expiration = expiration;
        try {
            this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        } catch (WeakKeyException ex) {
            throw new IllegalStateException(
                    "security.jwt.secret is too short for HS512. Provide at least 64 bytes (512 bits).", ex);
        }
    }

    public String generateToken(String email) {
        long now = System.currentTimeMillis();
        return generateToken(email, now, now + expiration);
    }

    String generateToken(String email, long issuedAt, long expiresAt) {
        return Jwts.builder()
                .setSubject(email)
                .setIssuedAt(new Date(issuedAt))
                .setExpiration(new Date(expiresAt))
                .signWith(secretKey, SignatureAlgorithm.HS512)
                .compact();
    }

    public String generateExpiredToken(String email) {
        long now = System.currentTimeMillis();
        return generateToken(email, now - expiration - 1000, now - 1000);
    }

    public TokenStatus getTokenStatus(String token) {
        return parseTokenStatus(token);
    }

    public boolean validateToken(String token, String email) {
        String subject = extractSubject(token);
        if (subject == null) {
            return false;
        }

        Date expiration = Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getExpiration();

        return email.equals(subject) && expiration.after(new Date());
    }

    public String extractSubject(String token) {
        try {
            return parseClaims(token).getSubject();
        } catch (ExpiredJwtException ex) {
            return ex.getClaims().getSubject();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private TokenStatus parseTokenStatus(String token) {
        try {
            parseClaims(token);
            return TokenStatus.VALID;
        } catch (ExpiredJwtException ex) {
            return TokenStatus.EXPIRED;
        } catch (RuntimeException ex) {
            return TokenStatus.INVALID;
        }
    }

    public enum TokenStatus {
        VALID,
        EXPIRED,
        INVALID
    }
}
