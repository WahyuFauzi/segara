package io.segara.app.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import io.segara.app.config.SegaraProperties;
import io.segara.core.port.AuthPrincipal;
import io.segara.core.port.TokenService;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.UnauthorizedException;
import io.segara.domain.identity.Role;
import io.segara.domain.identity.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;

/**
 * HMAC-SHA JWT implementation of {@link TokenService} backed by Spring
 * Security's Nimbus JOSE integration.
 *
 * <p>Nimbus signs and verifies directly through the JDK's JCA primitives and
 * Spring Security ships GraalVM hints for it, so token handling needs no
 * reflective class loading. The token carries the user's id, tenant and role;
 * the filter still reloads the user so disabled accounts and role changes take
 * effect immediately.
 */
@Component
public class JwtTokenService implements TokenService {

    private static final String CLAIM_TENANT = "tenantId";
    private static final String CLAIM_ROLE = "role";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final long ttlSeconds;

    public JwtTokenService(SegaraProperties properties) {
        Objects.requireNonNull(properties, "properties");
        String secret = properties.getAuth().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "segara.auth.secret must be at least 32 bytes for HS256");
        }
        SecretKey key = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        this.ttlSeconds = properties.getAuth().getTokenTtlMinutes() * 60;
        if (ttlSeconds <= 0) {
            throw new IllegalStateException("segara.auth.token-ttl-minutes must be positive");
        }
    }

    @Override
    public String issue(User user) {
        Objects.requireNonNull(user, "user");
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.id().value().toString())
                .claim(CLAIM_TENANT, user.tenantId().value().toString())
                .claim(CLAIM_ROLE, user.role().name())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Override
    public AuthPrincipal validate(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("missing bearer token");
        }
        try {
            Jwt jwt = decoder.decode(token);

            String subject = jwt.getSubject();
            String tenantId = jwt.getClaimAsString(CLAIM_TENANT);
            String role = jwt.getClaimAsString(CLAIM_ROLE);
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
