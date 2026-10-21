package io.segara.app.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.segara.app.config.SegaraProperties;
import io.segara.core.port.AuthPrincipal;
import io.segara.core.port.TokenService;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.UnauthorizedException;
import io.segara.domain.identity.Role;
import io.segara.domain.identity.User;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;

/**
 * HMAC-SHA JWT implementation of {@link TokenService}. The token carries the
 * user's id, tenant and role; the filter still reloads the user so disabled
 * accounts and role changes take effect immediately.
 */
@Component
public class JwtTokenService implements TokenService {

    private static final String CLAIM_TENANT = "tenantId";
    private static final String CLAIM_ROLE = "role";

    private final SecretKey key;
    private final long ttlSeconds;

    public JwtTokenService(SegaraProperties properties) {
        Objects.requireNonNull(properties, "properties");
        String secret = properties.getAuth().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "segara.auth.secret must be at least 32 bytes for HS256");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttlSeconds = properties.getAuth().getTokenTtlMinutes() * 60;
        if (ttlSeconds <= 0) {
            throw new IllegalStateException("segara.auth.token-ttl-minutes must be positive");
        }
    }

    @Override
    public String issue(User user) {
        Objects.requireNonNull(user, "user");
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.id().value().toString())
                .claim(CLAIM_TENANT, user.tenantId().value().toString())
                .claim(CLAIM_ROLE, user.role().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key)
                .compact();
    }

    @Override
    public AuthPrincipal validate(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("missing bearer token");
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String subject = claims.getSubject();
            String tenantId = claims.get(CLAIM_TENANT, String.class);
            String role = claims.get(CLAIM_ROLE, String.class);
            if (subject == null || tenantId == null || role == null) {
                throw new UnauthorizedException("invalid bearer token");
            }
            return new AuthPrincipal(
                    TenantId.of(tenantId),
                    UserId.of(subject),
                    Role.valueOf(role));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException("invalid or expired bearer token");
        }
    }

    @Override
    public long expiresInSeconds() {
        return ttlSeconds;
    }
}
