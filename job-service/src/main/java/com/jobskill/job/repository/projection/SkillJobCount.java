package com.jobskill.job.repository.projection;

import com.jobskill.job.entity.SkillCategory;

/** Number of postings that require one skill. */
public record SkillJobCount(Long skillId, String skillName, SkillCategory category, long jobCount) {
}
