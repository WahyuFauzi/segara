package io.segara.app.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import io.segara.app.config.SegaraProperties;
import io.segara.core.port.AuthPrincipal;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.UnauthorizedException;
import io.segara.domain.identity.Role;
import io.segara.domain.identity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenServiceTest {

    private static final String SECRET =
            "unit-test-secret-that-is-at-least-32-bytes-long";
    private static final String OTHER_SECRET =
            "a-different-secret-that-is-also-32-bytes!";
    private static final TenantId TENANT = TenantId.random();

    private static SegaraProperties properties(String secret, long ttlMinutes) {
        SegaraProperties properties = new SegaraProperties();
        properties.getAuth().setSecret(secret);
        properties.getAuth().setTokenTtlMinutes(ttlMinutes);
        return properties;
    }

    private static JwtTokenService service() {
        return new JwtTokenService(properties(SECRET, 60));
    }

    private static User user() {
        return User.create(TENANT, "jwt-user", "hash", Role.ADMIN, Instant.now());
    }

    private static String token(
            String subject, String tenantId, String role, Instant expiresAt, String secret) {
        SecretKey key = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(subject)
                .expiresAt(expiresAt);
        if (tenantId != null) {
            claims.claim("tenantId", tenantId);
        }
        if (role != null) {
            claims.claim("role", role);
        }
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims.build())).getTokenValue();
    }

    @Test
    void issuesATokenThatValidatesBackToThePrincipal() {
        JwtTokenService service = service();
        User user = user();

        String token = service.issue(user);
        AuthPrincipal principal = service.validate(token);

        assertEquals(TENANT, principal.tenantId());
        assertEquals(user.id(), principal.userId());
        assertEquals(Role.ADMIN, principal.role());
    }

    @Test
    void exposesTheConfiguredLifetime() {
        assertEquals(3600, service().expiresInSeconds());
        assertEquals(600, new JwtTokenService(properties(SECRET, 10)).expiresInSeconds());
    }

    @Test
    void rejectsExpiredTokens() {
        User user = user();
        String expired = token(
                user.id().value().toString(),
                user.tenantId().value().toString(),
                user.role().name(),
                Instant.now().minusSeconds(60),
                SECRET);

        UnauthorizedException error = assertThrows(
                UnauthorizedException.class, () -> service().validate(expired));

        assertTrue(error.getMessage().contains("expired"));
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        String forged = token(
                UserId.random().value().toString(),
                TENANT.value().toString(),
                Role.ADMIN.name(),
                Instant.now().plusSeconds(600),
                OTHER_SECRET);

        assertThrows(UnauthorizedException.class, () -> service().validate(forged));
    }

    @Test
    void rejectsTamperedSignatures() {
        String token = service().issue(user());
        int signatureStart = token.lastIndexOf('.') + 1;
        char original = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart)
                + (original == 'a' ? 'b' : 'a')
                + token.substring(signatureStart + 1);

        assertThrows(UnauthorizedException.class, () -> service().validate(tampered));
    }

    @Test
    void rejectsMissingBlankAndMalformedTokens() {
        JwtTokenService service = service();

        assertThrows(UnauthorizedException.class, () -> service.validate(null));
        assertThrows(UnauthorizedException.class, () -> service.validate(""));
        assertThrows(UnauthorizedException.class, () -> service.validate("   "));
        assertThrows(UnauthorizedException.class, () -> service.validate("not-a-jwt"));
        assertThrows(UnauthorizedException.class, () -> service.validate("a.b.c"));
    }

    @Test
    void rejectsTokensWithoutTheRequiredClaims() {
        String incomplete = token(
                UserId.random().value().toString(),
                null,
                null,
                Instant.now().plusSeconds(600),
                SECRET);

        UnauthorizedException error = assertThrows(
                UnauthorizedException.class, () -> service().validate(incomplete));

        assertTrue(error.getMessage().contains("invalid bearer token"));
    }

    @Test
    void refusesToStartWithAShortSecret() {
        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> new JwtTokenService(properties("too-short", 60)));

        assertTrue(error.getMessage().contains("at least 32 bytes"));
    }

    @Test
    void refusesToStartWithANonPositiveLifetime() {
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenService(properties(SECRET, 0)));
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenService(properties(SECRET, -5)));
    }
}
