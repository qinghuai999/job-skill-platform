package com.jobskill.job.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * The service's only source of "today". The analytics periods are defined in UTC by the API
     * contract, so the date must not depend on the time zone of the host the service runs on; and
     * tests replace this bean to pin the date.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
