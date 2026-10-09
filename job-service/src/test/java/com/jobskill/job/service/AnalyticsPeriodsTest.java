package com.jobskill.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class AnalyticsPeriodsTest {

    @Test
    void currentPeriodIsThe30DaysEndingTodayAndPreviousPeriodThe30DaysBeforeIt() {
        AnalyticsPeriods periods = AnalyticsPeriods.endingOn(LocalDate.of(2026, 6, 30));

        assertThat(periods.currentEnd()).isEqualTo("2026-06-30");     // today
        assertThat(periods.currentStart()).isEqualTo("2026-06-01");   // today - 29
        assertThat(periods.previousEnd()).isEqualTo("2026-05-31");    // today - 30
        assertThat(periods.previousStart()).isEqualTo("2026-05-02");  // today - 59
    }

    @Test
    void bothPeriodsAre30DaysLongAndAdjacentAcrossMonthAndYearBoundaries() {
        AnalyticsPeriods periods = AnalyticsPeriods.endingOn(LocalDate.of(2028, 3, 1)); // spans 29 Feb 2028

        assertThat(daysInclusive(periods.currentStart(), periods.currentEnd())).isEqualTo(30);
        assertThat(daysInclusive(periods.previousStart(), periods.previousEnd())).isEqualTo(30);
        assertThat(periods.previousEnd().plusDays(1)).isEqualTo(periods.currentStart());
        assertThat(periods.previousStart()).isEqualTo("2028-01-02");
    }

    private static long daysInclusive(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }
}
