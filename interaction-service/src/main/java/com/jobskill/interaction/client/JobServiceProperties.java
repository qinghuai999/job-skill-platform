package com.jobskill.interaction.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where job-service is and how long to wait for it. Both timeouts are mandatory and positive: without
 * them a hung job-service would hold request threads of this service indefinitely.
 *
 * @param baseUrl        scheme, host and port of job-service, without a path or trailing slash
 * @param connectTimeout longest wait for the TCP connection to be established
 * @param readTimeout    longest wait for the response once the request has been sent
 */
@Validated
@ConfigurationProperties(prefix = "app.job-service")
public record JobServiceProperties(
        @NotBlank String baseUrl,
        @NotNull @DurationMin(millis = 1) Duration connectTimeout,
        @NotNull @DurationMin(millis = 1) Duration readTimeout) {
}
