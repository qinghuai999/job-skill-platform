package com.jobskill.job.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

/** Composite primary key of {@code job_posting_skills}. */
@Embeddable
public record JobPostingSkillId(
        @Column(name = "job_posting_id", nullable = false) Long jobPostingId,
        @Column(name = "skill_id", nullable = false) Long skillId) implements Serializable {
}
