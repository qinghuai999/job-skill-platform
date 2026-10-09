package com.jobskill.job.repository;

import com.jobskill.job.entity.JobPostingSkill;
import com.jobskill.job.entity.JobPostingSkillId;
import com.jobskill.job.repository.projection.PostingSkill;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobPostingSkillRepository extends JpaRepository<JobPostingSkill, JobPostingSkillId> {

    /**
     * Skills of many postings in one statement, so a page of N postings costs one query instead of N.
     * Rows come back ordered by skill name, which is the order the API lists a posting's skills in.
     */
    @Query("""
            SELECT new com.jobskill.job.repository.projection.PostingSkill(link.id.jobPostingId, skill.id, skill.name)
            FROM JobPostingSkill link
            JOIN Skill skill ON skill.id = link.id.skillId
            WHERE link.id.jobPostingId IN :jobPostingIds
            ORDER BY skill.name, skill.id
            """)
    List<PostingSkill> findSkillsOf(@Param("jobPostingIds") Collection<Long> jobPostingIds);

    /**
     * Removes every skill link of a posting with a single DELETE. Executed immediately (not at flush),
     * so links inserted afterwards in the same transaction cannot collide with the removed rows.
     */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM JobPostingSkill link WHERE link.id.jobPostingId = :jobPostingId")
    void deleteByJobPostingId(@Param("jobPostingId") Long jobPostingId);
}
