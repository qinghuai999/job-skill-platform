package com.jobskill.job.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * The service's only source of "today". The analytics periods are defined in the business time
     * zone by the API contract, so the date must come from that zone and not from whatever zone the
     * host or container happens to run in; and tests replace this bean to pin the date.
     */
    @Bean
    Clock clock(BusinessTimeProperties businessTime) {
        return Clock.system(businessTime.timeZone());
    }
}
