package com.jobskill.job.dto.response;

import com.jobskill.job.entity.EmploymentType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code JobSummary} in docs/API_CONTRACT.md: a job as shown in lists and returned by the batch lookup.
 *
 * @param skills ordered by skill name
 */
public record JobSummaryResponse(
        Long id,
        String title,
        Long roleId,
        String roleName,
        Long companyId,
        String companyName,
        String location,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        EmploymentType employmentType,
        LocalDate postedDate,
        List<SkillRefResponse> skills) {
}
