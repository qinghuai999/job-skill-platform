package com.jobskill.interaction.repository;

import com.jobskill.interaction.entity.Favourite;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavouriteRepository extends JpaRepository<Favourite, Long> {

    /**
     * Newest first. {@code created_at} has one-second resolution, so the id breaks ties between
     * favourites saved within the same second and keeps the order stable.
     */
    List<Favourite> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Limit limit);

    /**
     * The caller uses the result as a set, so the order only has to be stable. Ordering by job id lets
     * MySQL answer from the unique key {@code (user_id, job_posting_id)} alone, without touching rows.
     */
    @Query("select f.jobPostingId from Favourite f where f.userId = :userId order by f.jobPostingId")
    List<Long> findJobPostingIdsByUserId(@Param("userId") Long userId);

    /**
     * One DELETE statement instead of Spring Data's derived delete, which would first load the entity.
     * Deleting nothing is not an error, which is what makes removing a favourite idempotent.
     */
    @Modifying
    @Query("delete from Favourite f where f.userId = :userId and f.jobPostingId = :jobPostingId")
    int deleteByUserIdAndJobPostingId(@Param("userId") Long userId, @Param("jobPostingId") Long jobPostingId);
}
