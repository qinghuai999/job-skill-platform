package com.jobskill.job.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Pins "today" for every integration test, so period boundaries can be asserted to the day and no
 * test changes its result when it happens to run around midnight.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FixedClockConfiguration {

    public static final LocalDate TODAY = LocalDate.of(2026, 6, 30);

    /**
     * Half an hour before midnight UTC: on any host east of UTC the local date is already 1 July,
     * so code that derived "today" from the host's time zone instead of the clock would be caught.
     */
    private static final Instant NOW = Instant.parse("2026-06-30T23:30:00Z");

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }
}
