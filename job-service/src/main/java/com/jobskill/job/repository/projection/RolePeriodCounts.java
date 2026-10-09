package com.jobskill.job.repository.projection;

/** Postings of one role in the current and in the previous analytics period. */
public record RolePeriodCounts(Long roleId, String roleName, long currentCount, long previousCount) {
}
