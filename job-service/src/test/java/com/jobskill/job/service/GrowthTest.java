package com.jobskill.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GrowthTest {

    @ParameterizedTest(name = "{0} now, {1} before -> {2}")
    @CsvSource({
            "236,   200,    0.1800",   // the contract's example: +18%
            "200,   200,    0.0000",
            "150,   200,   -0.2500",
            "0,     200,   -1.0000",   // the role disappeared
            "600,   200,    2.0000",   // more than +100% is not capped
            "4,     3,      0.3333",   // 0.33333... rounds down
            "5,     3,      0.6667",   // 0.66666... rounds up
            "20001, 20000,  0.0001",   // exactly 0.00005: half rounds away from zero
            "19999, 20000, -0.0001"    // exactly -0.00005: likewise
    })
    void rateIsTheChangeRelativeToThePreviousPeriodWithFourDecimals(long current, long previous, String expected) {
        Growth growth = Growth.between(current, previous);

        // equals, not compareTo: the scale is part of the contract ("rounded to four decimal places").
        assertThat(growth.rate()).isEqualTo(new BigDecimal(expected));
        assertThat(growth.isNew()).isFalse();
    }

    @Test
    void roleWithoutPostingsInThePreviousPeriodIsNewAndHasNoRate() {
        Growth growth = Growth.between(7, 0);

        assertThat(growth.rate()).isNull();
        assertThat(growth.isNew()).isTrue();
    }

    @Test
    void roleWithoutPostingsInEitherPeriodIsNeitherGrowingNorNew() {
        Growth growth = Growth.between(0, 0);

        assertThat(growth.rate()).isNull();
        assertThat(growth.isNew()).isFalse();
    }

    @Test
    void negativeCountsAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> Growth.between(-1, 5));
        assertThatIllegalArgumentException().isThrownBy(() -> Growth.between(5, -1));
    }
}
