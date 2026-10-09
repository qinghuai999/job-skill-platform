package com.jobskill.job.service;

import java.time.LocalDate;

/**
 * The two adjacent periods that trend analytics compare. All four dates are inclusive.
 *
 * <pre>
 *   previous period: today-59 .. today-30   (30 days)
 *   current period:  today-29 .. today      (30 days, ending today)
 * </pre>
 */
public record AnalyticsPeriods(
        LocalDate previousStart,
        LocalDate previousEnd,
        LocalDate currentStart,
        LocalDate currentEnd) {

    static final int PERIOD_LENGTH_DAYS = 30;

    /** @param today the current date in the business time zone */
    public static AnalyticsPeriods endingOn(LocalDate today) {
        // "30 days ending today" includes today itself, hence one day less than the length.
        LocalDate currentStart = today.minusDays(PERIOD_LENGTH_DAYS - 1);
        return new AnalyticsPeriods(
                currentStart.minusDays(PERIOD_LENGTH_DAYS),
                currentStart.minusDays(1),
                currentStart,
                today);
    }
}
