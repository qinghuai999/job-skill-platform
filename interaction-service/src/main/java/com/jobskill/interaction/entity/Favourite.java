package com.jobskill.interaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A job a user has saved.
 *
 * <p>{@code userId} and {@code jobPostingId} are plain ids, not associations: users and job postings
 * belong to other services, so there is nothing in this schema to join to. A favourite is never
 * modified after it is created, only deleted, hence no setters.
 */
@Entity
@Table(name = "favourites")
public class Favourite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "job_posting_id", nullable = false, updatable = false)
    private Long jobPostingId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected Favourite() {
    }

    public Favourite(long userId, long jobPostingId, Instant createdAt) {
        this.userId = userId;
        this.jobPostingId = jobPostingId;
        this.createdAt = createdAt;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
