package com.jobskill.interaction.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Displayable job data inside a favourite or history entry: the {@code JobSummary} shape of
 * docs/API_CONTRACT.md, so the frontend renders a job the same way wherever it came from.
 *
 * <p>Deliberately a separate type from the client's {@code JobSummary}. That one describes what
 * job-service sends and is lenient about it; this one is what this service promises its own callers.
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
        String employmentType,
        LocalDate postedDate,
        List<SkillResponse> skills) {

    public record SkillResponse(Long id, String name) {
    }
}
