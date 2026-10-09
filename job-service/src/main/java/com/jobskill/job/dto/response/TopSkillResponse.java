package com.jobskill.job.dto.response;

/** A skill and the number of a role's postings that require it. */
public record TopSkillResponse(Long skillId, String skillName, long jobCount) {
}
