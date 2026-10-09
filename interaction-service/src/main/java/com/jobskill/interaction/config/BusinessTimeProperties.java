package com.jobskill.interaction.config;

import jakarta.validation.constraints.NotNull;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param timeZone the zone in which the business reads the calendar: it decides which day is
 *                 "today" and which zone log timestamps are written in. Stored timestamps are
 *                 instants and do not depend on it.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record BusinessTimeProperties(@NotNull ZoneId timeZone) {
}
