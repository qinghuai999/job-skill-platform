package com.jobskill.job.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobskill.job.service.AnalyticsPeriods;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

class BusinessTimeTest {

    private static final ZoneId BRISBANE = ZoneId.of("Australia/Brisbane");

    @Test
    void theServiceClockRunsInTheConfiguredBusinessZone() {
        Clock clock = new ClockConfig().clock(new BusinessTimeProperties(BRISBANE));

        assertThat(clock.getZone()).isEqualTo(BRISBANE);
    }

    @Test
    void businessZoneDefaultsToBrisbaneInApplicationYml() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))
                .forEach(environment.getPropertySources()::addLast);

        assertThat(environment.getProperty("app.time-zone")).isEqualTo("Australia/Brisbane");
    }

    @Test
    void theCurrentPeriodEndsOnTheBrisbaneDateEvenWhileUtcIsStillOnThePreviousDay() {
        // 01:00 on 1 July in Brisbane is 15:00 on 30 June in UTC.
        Clock earlyMorningInBrisbane = Clock.fixed(Instant.parse("2026-06-30T15:00:00Z"), BRISBANE);

        AnalyticsPeriods periods = AnalyticsPeriods.endingOn(LocalDate.now(earlyMorningInBrisbane));

        assertThat(periods.currentEnd()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(periods.currentStart()).isEqualTo(LocalDate.of(2026, 6, 2));
    }
}
