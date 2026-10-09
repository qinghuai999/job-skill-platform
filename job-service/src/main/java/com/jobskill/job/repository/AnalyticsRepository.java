package com.jobskill.job.repository;

import com.jobskill.job.entity.JobPosting;
import com.jobskill.job.repository.projection.RoleJobCount;
import com.jobskill.job.repository.projection.RolePeriodCounts;
import com.jobskill.job.repository.projection.RoleStatistics;
import com.jobskill.job.repository.projection.SkillJobCount;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Aggregate queries behind the dashboard and the role comparison.
 *
 * <p>Every method lets MySQL do the grouping and counting and returns at most one row per role or per
 * skill, so the cost in the application does not grow with the number of postings. The period
 * boundaries are parameters (inclusive on both ends) because "today" is decided by the caller's clock,
 * never by the database server's.
 */
public interface AnalyticsRepository extends Repository<JobPosting, Long> {

    /** Roles by total number of postings, most first; ties are listed alphabetically. */
    @Query("""
            SELECT new com.jobskill.job.repository.projection.RoleJobCount(role.id, role.name, COUNT(*))
            FROM JobPosting posting
            JOIN posting.role role
            GROUP BY role.id, role.name
            ORDER BY COUNT(*) DESC, role.name ASC
            """)
    List<RoleJobCount> findRolesByPostingCount(Limit limit);

    /**
     * Skills by number of postings that require them, most first; ties are listed alphabetically.
     * A posting links to a skill at most once (primary key of the link table), so counting link rows
     * is counting postings. Served by idx_jps_skill without touching job_postings.
     */
    @Query("""
            SELECT new com.jobskill.job.repository.projection.SkillJobCount(
                skill.id, skill.name, skill.category, COUNT(*))
            FROM JobPostingSkill link
            JOIN Skill skill ON skill.id = link.id.skillId
            GROUP BY skill.id, skill.name, skill.category
            ORDER BY COUNT(*) DESC, skill.name ASC
            """)
    List<SkillJobCount> findSkillsByPostingCount(Limit limit);

    /**
     * Per role, the number of postings in the current and in the previous period, in one pass over
     * the postings dated within the two periods (a range scan on idx_job_posted_date).
     *
     * <p>The two periods are adjacent, so within that range a posting belongs to the current period
     * exactly when it is dated on or after {@code currentStart}. A role without any posting in the
     * range produces no row, which is how roles "with no postings in either period" drop out.
     */
    @Query("""
            SELECT new com.jobskill.job.repository.projection.RolePeriodCounts(
                role.id,
                role.name,
                SUM(CASE WHEN posting.postedDate >= :currentStart THEN 1L ELSE 0L END),
                SUM(CASE WHEN posting.postedDate < :currentStart THEN 1L ELSE 0L END))
            FROM JobPosting posting
            JOIN posting.role role
            WHERE posting.postedDate BETWEEN :previousStart AND :currentEnd
            GROUP BY role.id, role.name
            """)
    List<RolePeriodCounts> countPostingsPerRoleInPeriods(
            @Param("previousStart") LocalDate previousStart,
            @Param("currentStart") LocalDate currentStart,
            @Param("currentEnd") LocalDate currentEnd);

    /**
     * Everything the comparison needs about the given roles except their top skills, in one statement.
     *
     * <p>Unlike the trending query this one must see all postings of the roles (for the total and the
     * average), so the period counts are conditional sums rather than a WHERE clause.
     *
     * <p>Average salary: {@code (salaryMin + salaryMax) / 2} is NULL when either bound is missing and
     * AVG skips NULLs, so postings without both bounds are ignored and a role with none yields NULL.
     * A role without postings produces no row.
     */
    @Query("""
            SELECT new com.jobskill.job.repository.projection.RoleStatistics(
                posting.role.id,
                COUNT(*),
                AVG((posting.salaryMin + posting.salaryMax) / 2),
                SUM(CASE WHEN posting.postedDate BETWEEN :currentStart AND :currentEnd THEN 1L ELSE 0L END),
                SUM(CASE WHEN posting.postedDate BETWEEN :previousStart AND :previousEnd THEN 1L ELSE 0L END))
            FROM JobPosting posting
            WHERE posting.role.id IN :roleIds
            GROUP BY posting.role.id
            """)
    List<RoleStatistics> findRoleStatistics(
            @Param("roleIds") Collection<Long> roleIds,
            @Param("previousStart") LocalDate previousStart,
            @Param("previousEnd") LocalDate previousEnd,
            @Param("currentStart") LocalDate currentStart,
            @Param("currentEnd") LocalDate currentEnd);

    /** The skills most often required by postings of one role, most first; ties alphabetically. */
    @Query("""
            SELECT new com.jobskill.job.repository.projection.SkillJobCount(
                skill.id, skill.name, skill.category, COUNT(*))
            FROM JobPostingSkill link
            JOIN JobPosting posting ON posting.id = link.id.jobPostingId
            JOIN Skill skill ON skill.id = link.id.skillId
            WHERE posting.role.id = :roleId
            GROUP BY skill.id, skill.name, skill.category
            ORDER BY COUNT(*) DESC, skill.name ASC
            """)
    List<SkillJobCount> findMostRequiredSkillsOfRole(@Param("roleId") Long roleId, Limit limit);
}
