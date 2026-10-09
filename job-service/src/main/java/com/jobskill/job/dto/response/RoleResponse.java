package com.jobskill.job.dto.response;

import com.jobskill.job.entity.JobRoleCategory;

public record RoleResponse(Long id, String name, JobRoleCategory category) {
}
