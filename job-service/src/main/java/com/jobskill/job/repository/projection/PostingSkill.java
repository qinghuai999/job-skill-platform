package com.jobskill.job.repository.projection;

/** One skill required by one posting, as read for a batch of postings at once. */
public record PostingSkill(Long jobPostingId, Long skillId, String skillName) {
}
