package com.jobskill.interaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * The most recent time a user opened a job: one row per user and job.
 *
 * <p>This entity is only ever read. Rows are written by the atomic upsert in
 * {@code BrowsingHistoryRepository}, because "insert or refresh" done as a read followed by a write
 * would race with a second view of the same job. That is why there is no public constructor and no setter.
 */
@Entity
@Table(name = "browsing_history")
public class BrowsingHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "job_posting_id", nullable = false, updatable = false)
    private Long jobPostingId;

    @Column(name = "last_viewed_at", nullable = false)
    private Instant lastViewedAt;

    /** Required by JPA. */
    protected BrowsingHistory() {
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getJobPostingId() {
        return jobPostingId;
    }

    public Instant getLastViewedAt() {
        return lastViewedAt;
    }
}
