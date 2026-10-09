package com.jobskill.job.dto.response;

import com.jobskill.job.entity.SkillCategory;

public record SkillResponse(Long id, String name, SkillCategory category) {
}
