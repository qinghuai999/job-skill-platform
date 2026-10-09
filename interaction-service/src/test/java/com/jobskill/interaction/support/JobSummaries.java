package com.jobskill.interaction.support;

import com.jobskill.interaction.client.JobSummary;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Job data as job-service would return it, for tests that script the mocked client. */
public final class JobSummaries {

    private JobSummaries() {
    }

    /** A fully populated job whose title carries the id, so assertions can tell jobs apart. */
    public static JobSummary job(long id) {
        return new JobSummary(id, "Job " + id, 1L, "Backend Developer", 7L, "ABC Technology", "Sydney",
                new BigDecimal("110000"), new BigDecimal("140000"), "FULL_TIME", LocalDate.of(2026, 10, 1),
                List.of(new JobSummary.Skill(1L, "Java"), new JobSummary.Skill(11L, "Spring Boot")));
    }

    /** A job that advertises no salary: both bounds are {@code null} in the contract. */
    public static JobSummary jobWithoutSalary(long id) {
        return new JobSummary(id, "Job " + id, 3L, "Data Engineer", 9L, "Data Co", "Melbourne",
                null, null, "CONTRACT", LocalDate.of(2026, 9, 15), List.of());
    }
}
