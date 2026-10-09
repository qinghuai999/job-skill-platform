package com.jobskill.job.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * How the number of postings of a role changed from the previous period to the current one.
 * The single definition used by both the trending list and the role comparison.
 *
 * @param rate  {@code (current - previous) / previous} as a fraction with four decimals
 *              ({@code 0.1800} is +18%, {@code -1.0000} means the role disappeared); {@code null}
 *              when there is no previous period to compare with
 * @param isNew the role has postings now and had none in the previous period. Such a role is
 *              flagged instead of being given a rate, because growth from zero is not a number
 */
public record Growth(BigDecimal rate, boolean isNew) {

    static final int RATE_SCALE = 4;

    public static Growth between(long currentCount, long previousCount) {
        if (currentCount < 0 || previousCount < 0) {
            throw new IllegalArgumentException("Posting counts cannot be negative");
        }
        if (previousCount == 0) {
            return new Growth(null, currentCount > 0);
        }
        BigDecimal rate = BigDecimal.valueOf(currentCount - previousCount)
                .divide(BigDecimal.valueOf(previousCount), RATE_SCALE, RoundingMode.HALF_UP);
        return new Growth(rate, false);
    }
}
