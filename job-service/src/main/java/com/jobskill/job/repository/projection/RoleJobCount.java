package com.jobskill.job.repository.projection;

/** Number of postings of one role. */
public record RoleJobCount(Long roleId, String roleName, long jobCount) {
}
