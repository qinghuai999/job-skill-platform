package com.jobskill.job.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/**
 * One row of the "Trending roles" dashboard widget. Also the JSON stored in the Redis cache.
 *
 * @param growthRate fraction with four decimals ({@code 0.1800} is +18%); {@code null} for a new role
 * @param isNew      the role had postings in the current period and none in the previous one.
 *                   Named explicitly so the JSON property is {@code isNew} and not {@code new}.
 */
public record TrendingRoleResponse(
        Long roleId,
        String roleName,
        long currentCount,
        long previousCount,
        BigDecimal growthRate,
        @JsonProperty("isNew") boolean isNew) {
}
