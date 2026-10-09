package com.jobskill.job.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

/** @param roles in the order the ids were requested */
public record RoleComparisonResponse(List<RoleMetrics> roles) {

    /**
     * @param jobCount      all postings of the role, regardless of date
     * @param averageSalary mean salary midpoint with two decimals; {@code null} when no posting of the
     *                      role advertises both bounds
     * @param growthRate    see {@link TrendingRoleResponse}; also {@code null} when the role has no
     *                      postings in either period
     * @param topSkills     at most three, most required first
     */
    public record RoleMetrics(
            Long roleId,
            String roleName,
            long jobCount,
            BigDecimal averageSalary,
            long currentCount,
            long previousCount,
            BigDecimal growthRate,
            @JsonProperty("isNew") boolean isNew,
            List<TopSkillResponse> topSkills) {
    }
}
