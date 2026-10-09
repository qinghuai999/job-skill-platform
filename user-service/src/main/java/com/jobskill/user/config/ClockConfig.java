package com.jobskill.user.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * The one source of "now" for the service, injected so that tests can pin it to a fixed instant.
     * It runs in the business time zone so every service agrees on what "today" is.
     */
    @Bean
    Clock clock(BusinessTimeProperties businessTime) {
        return Clock.system(businessTime.timeZone());
    }
}
