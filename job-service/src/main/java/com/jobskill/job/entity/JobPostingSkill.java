package com.jobskill.job.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * States that a job posting requires a skill: one row of the many-to-many link table.
 *
 * <p>Mapped as an entity of its own, with plain ids instead of associations, so that the queries
 * touching it stay explicit: one query loads the skills of a whole page of postings, one statement
 * removes all links of a posting, and the skill analytics aggregate over this table directly.
 */
@Entity
@Table(name = "job_posting_skills")
public class JobPostingSkill implements Persistable<JobPostingSkillId> {

    @EmbeddedId
    private JobPostingSkillId id;

    /**
     * The key is assigned by the application, so Spring Data cannot tell a new link from an existing
     * one by looking at the id and would issue a SELECT before every INSERT. Tracking it here avoids that.
     */
    @Transient
    private boolean persisted;

    /** Required by JPA. */
    protected JobPostingSkill() {
    }

    public JobPostingSkill(long jobPostingId, long skillId) {
        this.id = new JobPostingSkillId(jobPostingId, skillId);
    }

    @Override
    public JobPostingSkillId getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return !persisted;
    }

    @PostLoad
    @PostPersist
    void markPersisted() {
        this.persisted = true;
    }
}
