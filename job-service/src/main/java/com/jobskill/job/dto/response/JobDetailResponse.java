package com.jobskill.job.dto.response;

import com.jobskill.job.entity.EmploymentType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code JobDetail} in docs/API_CONTRACT.md: every {@link JobSummaryResponse} field plus the description.
 *
 * @param skills      ordered by skill name
 * @param description may be {@code null}
 */
public record JobDetailResponse(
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
        List<SkillRefResponse> skills,
        String description) {
}
