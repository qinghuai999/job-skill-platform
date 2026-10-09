package com.jobskill.interaction.repository;

import com.jobskill.interaction.entity.BrowsingHistory;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BrowsingHistoryRepository extends JpaRepository<BrowsingHistory, Long> {

    /**
     * Records a view with a single statement: the first view of a job inserts a row, every later one
     * only moves {@code last_viewed_at}.
     *
     * <p>MySQL decides between the two under the unique key {@code uk_history_user_job}, so two
     * simultaneous views of the same job by the same user can neither create two rows nor fail with a
     * duplicate-key error, which a "select, then insert or update" in Java could. A repeat view consumes
     * an auto-increment value without using it; with a BIGINT id the resulting gaps are harmless.
     */
    @Modifying
    @Query(value = """
            INSERT INTO browsing_history (user_id, job_posting_id, last_viewed_at)
            VALUES (:userId, :jobPostingId, :viewedAt)
            ON DUPLICATE KEY UPDATE last_viewed_at = :viewedAt
            """, nativeQuery = true)
    void upsertView(@Param("userId") Long userId, @Param("jobPostingId") Long jobPostingId,
            @Param("viewedAt") Instant viewedAt);

    /**
     * Most recently viewed first. {@code last_viewed_at} has one-second resolution, so the id keeps
     * the order stable for jobs viewed within the same second.
     */
    List<BrowsingHistory> findByUserIdOrderByLastViewedAtDescIdDesc(Long userId, Limit limit);

    /** One DELETE statement; deleting nothing is not an error, which keeps the operation idempotent. */
    @Modifying
    @Query("delete from BrowsingHistory h where h.userId = :userId and h.jobPostingId = :jobPostingId")
    int deleteByUserIdAndJobPostingId(@Param("userId") Long userId, @Param("jobPostingId") Long jobPostingId);
}
