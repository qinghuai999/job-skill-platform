package com.jobskill.interaction.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A job as job-service describes it in the batch lookup ({@code JobSummary} in docs/API_CONTRACT.md).
 *
 * <p>This is job-service's data, only relayed by this service. Unknown properties are ignored so that
 * job-service can add fields without breaking favourites and history, and {@code employmentType} stays a
 * string for the same reason: a new employment type must not require a release of this service.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JobSummary(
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
        List<Skill> skills) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Skill(Long id, String name) {
    }
}
