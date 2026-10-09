package com.jobskill.job.dto.response;

/** One row of the "Popular roles" dashboard widget. Also the JSON stored in the Redis cache. */
public record PopularRoleResponse(Long roleId, String roleName, long jobCount) {
}
