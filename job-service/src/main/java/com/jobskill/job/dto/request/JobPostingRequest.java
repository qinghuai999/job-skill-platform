package com.jobskill.job.dto.request;

import com.jobskill.job.entity.EmploymentType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Body of both {@code POST /api/jobs} and {@code PUT /api/jobs/{id}}: an update replaces every field,
 * so the two operations accept exactly the same data under exactly the same rules.
 *
 * <p>The size limits mirror the column sizes in V1__create_job_schema.sql. {@code @Digits} does the
 * same for DECIMAL(12,2): without it an oversized amount would surface as a database error.
 * Whether {@code roleId} and the {@code skillIds} exist is checked by the service, inside the
 * transaction that writes the posting.
 *
 * @param companyName matched to an existing company by trimmed, case-insensitive name, or created
 * @param skillIds    may be empty; duplicates are ignored
 */
@SalaryRange
public record JobPostingRequest(
        @NotNull Long roleId,
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 200) String companyName,
        @NotBlank @Size(max = 150) String location,
        @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal salaryMin,
        @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal salaryMax,
        @NotNull EmploymentType employmentType,
        @NotNull LocalDate postedDate,
        @Size(max = 10000) String description,
        @NotNull List<@NotNull Long> skillIds) {
}
