package com.jobskill.interaction.support;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Mints real HS256 tokens so tests exercise the same verification path as production requests. */
public final class JwtTestSupport {

    /** Must equal {@code app.security.jwt.secret} in application-test.yml. */
    public static final String TEST_SECRET = "test-only-signing-key-of-at-least-32-bytes";
    public static final String ISSUER = "job-skill-platform";

    private JwtTestSupport() {
    }

    public static String bearer(long userId, String role) {
        return "Bearer " + token(userId, role, Duration.ofHours(1), TEST_SECRET);
    }

    public static String expiredBearer(long userId, String role) {
        return "Bearer " + token(userId, role, Duration.ofHours(-1), TEST_SECRET);
    }

    public static String bearerSignedWithWrongKey(long userId, String role) {
        return "Bearer " + token(userId, role, Duration.ofHours(1), "a-different-signing-key-of-32-bytes-or-more");
    }

    private static String token(long userId, String role, Duration validFor, String secret) {
        Instant expiresAt = Instant.now().plus(validFor);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(Long.toString(userId))
                .claim("role", role)
                .issuedAt(expiresAt.minus(Duration.ofHours(1)))
                .expiresAt(expiresAt)
                .build();
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
