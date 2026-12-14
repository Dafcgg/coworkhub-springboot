package com.coworkhub.security;

import com.coworkhub.persistence.entity.UserAccount;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final Clock utcClock;
    private final long expirationMinutes;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-minutes:60}") long expirationMinutes,
            @Qualifier("utcClock") Clock utcClock) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.utcClock = utcClock;
        this.expirationMinutes = expirationMinutes;
    }

    public String issue(UserAccount account) {
        Instant issuedAt = utcClock.instant();
        var builder = Jwts.builder()
                .subject(account.getUsername())
                .claim("role", account.getRole().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plusSeconds(expirationMinutes * 60)));
        if (account.getMember() != null) {
            builder.claim("miembroId", account.getMember().getId());
        }
        return builder.signWith(signingKey).compact();
    }

    public String username(String token) {
        Claims claims = Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
        return claims.getSubject();
    }

    public long expiresInSeconds() {
        return expirationMinutes * 60;
    }
}
