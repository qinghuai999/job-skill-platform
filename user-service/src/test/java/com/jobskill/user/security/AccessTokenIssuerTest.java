package com.jobskill.user.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobskill.user.entity.UserRole;
import com.jobskill.user.support.JwtTestSupport;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** Plain unit test: a fixed clock and a non-default lifetime show where each timestamp comes from. */
class AccessTokenIssuerTest {

    /** The fraction of a second must not survive into the token: JWT timestamps are whole seconds. */
    private static final Instant NOW = Instant.parse("2026-10-09T10:30:00.750Z");

    private final JwtProperties properties =
            new JwtProperties(JwtTestSupport.TEST_SECRET, JwtTestSupport.ISSUER, Duration.ofMinutes(15));
    private final JwtConfig jwtConfig = new JwtConfig();
    private final SecretKey secretKey = jwtConfig.jwtSecretKey(properties);
    private final AccessTokenIssuer issuer =
            new AccessTokenIssuer(jwtConfig.jwtEncoder(secretKey), properties, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void tokenCarriesExactlyTheContractClaims() {
        AccessToken token = issuer.issue(42, UserRole.ADMIN);

        Jwt jwt = verifySignature(token.value());
        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
        assertThat(jwt.getClaims()).containsOnlyKeys("iss", "sub", "role", "iat", "exp");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("job-skill-platform");
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("ADMIN");
    }

    @Test
    void lifetimeComesFromTheConfigurationAndStartsAtTheClockInstant() {
        AccessToken token = issuer.issue(42, UserRole.USER);

        Jwt jwt = verifySignature(token.value());
        assertThat(jwt.getIssuedAt()).isEqualTo(Instant.parse("2026-10-09T10:30:00Z"));
        assertThat(jwt.getExpiresAt()).isEqualTo(Instant.parse("2026-10-09T10:45:00Z"));
        assertThat(token.expiresInSeconds()).isEqualTo(900);
    }

    /**
     * Checks the signature only. The production decoder would also compare {@code exp} with the
     * real time and reject a token issued at the fixed test instant.
     */
    private Jwt verifySignature(String token) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        return decoder.decode(token);
    }
}
