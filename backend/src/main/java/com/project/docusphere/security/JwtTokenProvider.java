package com.project.docusphere.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);
    private static final int MIN_SECRET_BYTES = 32;

    @Value("${app.jwt.secret:}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-ms:86400000}")
    private long jwtExpirationMs;

    private SecretKey signingKey;

    @PostConstruct
    void init() {
        if (jwtSecret == null || jwtSecret.isBlank()) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET (app.jwt.secret) must be configured and at least 32 bytes long. Refusing to start without a signing secret.");
        }
        String trimmed = jwtSecret.trim();
        byte[] keyBytes;
        try {
            // Support Base64-encoded secrets when valid and >= 32 bytes; otherwise fall back to UTF-8 bytes
            byte[] decoded = Decoders.BASE64.decode(trimmed);
            keyBytes = decoded.length >= MIN_SECRET_BYTES ? decoded : trimmed.getBytes(StandardCharsets.UTF_8);
        } catch (DecodingException | IllegalArgumentException e) {
            keyBytes = trimmed.getBytes(StandardCharsets.UTF_8);
        }

        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET (app.jwt.secret) is too short (" + keyBytes.length + " bytes). Minimum required is " + MIN_SECRET_BYTES + " bytes.");
        }
        if (jwtExpirationMs <= 0) {
            throw new IllegalStateException("app.jwt.expiration-ms must be positive.");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(Authentication authentication) {
        UserDetails userPrincipal = (UserDetails) authentication.getPrincipal();
        return generateTokenFromUsername(userPrincipal.getUsername());
    }

    public String generateTokenFromUsername(String username) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        return Jwts.builder()
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public String getUsernameFromJwt(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();

        return claims.getSubject();
    }

    public boolean validateToken(String authToken) {
        try {
            Jwts.parserBuilder().setSigningKey(signingKey).build().parseClaimsJws(authToken);
            return true;
        } catch (io.jsonwebtoken.security.SecurityException | MalformedJwtException e) {
            log.debug("Rejected JWT with invalid signature or format");
        } catch (ExpiredJwtException e) {
            log.debug("Rejected expired JWT");
        } catch (UnsupportedJwtException e) {
            log.debug("Rejected unsupported JWT");
        } catch (IllegalArgumentException e) {
            log.debug("Rejected empty JWT claims");
        }
        return false;
    }
}
