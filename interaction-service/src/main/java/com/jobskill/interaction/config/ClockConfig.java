package com.jobskill.interaction.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * The service's only source of "now". Timestamps are set in code from this clock rather than by
     * database defaults, so tests can fix and move time. They are stored as instants, so the zone
     * only matters when a date is derived from them; it is the business time zone for consistency
     * with the other services.
     */
    @Bean
    Clock clock(BusinessTimeProperties businessTime) {
        return Clock.system(businessTime.timeZone());
    }
}
