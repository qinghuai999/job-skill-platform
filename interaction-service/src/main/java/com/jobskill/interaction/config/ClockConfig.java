package com.jobskill.interaction.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * The service's only source of "now". Timestamps are set in code from this clock rather than by
     * database defaults, so tests can fix and move time, and UTC matches the zone the JDBC session is pinned to.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
