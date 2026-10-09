package com.jobskill.job.dto.response;

import com.jobskill.job.entity.SkillCategory;

/** One row of the "Popular skills" dashboard widget. Also the JSON stored in the Redis cache. */
public record PopularSkillResponse(Long skillId, String skillName, SkillCategory category, long jobCount) {
}
