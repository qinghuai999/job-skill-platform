package com.jobskill.user.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings shared by the three services.
 *
 * @param secret HS256 signing key; every service must be given the same value
 * @param issuer value written to and required in the {@code iss} claim
 * @param ttl    lifetime of an access token issued at login
 */
@Validated
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(@NotBlank String secret, @NotBlank String issuer, @NotNull Duration ttl) {
}
