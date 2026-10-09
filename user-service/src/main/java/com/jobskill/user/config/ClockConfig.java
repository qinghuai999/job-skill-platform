package com.jobskill.user.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** The one source of "now" for the service, injected so that tests can pin it to a fixed instant. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
