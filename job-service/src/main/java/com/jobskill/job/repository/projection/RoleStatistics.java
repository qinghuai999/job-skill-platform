package com.jobskill.job.repository.projection;

/**
 * Aggregates of one role's postings for the comparison page.
 *
 * @param averageSalary unrounded mean of the salary midpoints, or {@code null} when no posting of the
 *                      role advertises both bounds
 */
public record RoleStatistics(Long roleId, long jobCount, Double averageSalary, long currentCount,
        long previousCount) {
}
