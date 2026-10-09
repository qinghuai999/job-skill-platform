package com.jobskill.interaction.security;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings shared by the three services.
 *
 * @param secret HS256 signing key; must equal the key user-service signs tokens with
 * @param issuer value required in the {@code iss} claim
 */
@Validated
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(@NotBlank String secret, @NotBlank String issuer) {
}
