package com.jobskill.job.repository;

import com.jobskill.job.entity.JobPosting;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Every read used to build an API response fetches the role and the company in the same statement
 * (both are many-to-one, so the join neither multiplies rows nor disturbs LIMIT/OFFSET). The skills
 * are loaded separately for the whole result with {@link JobPostingSkillRepository#findSkillsOf}.
 */
public interface JobPostingRepository extends JpaRepository<JobPosting, Long>, JpaSpecificationExecutor<JobPosting> {

    /** The entity graph applies to the page query only; the count query stays free of the two joins. */
    @Override
    @EntityGraph(attributePaths = {"role", "company"})
    Page<JobPosting> findAll(Specification<JobPosting> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"role", "company"})
    Optional<JobPosting> findWithRoleAndCompanyById(Long id);

    @EntityGraph(attributePaths = {"role", "company"})
    List<JobPosting> findWithRoleAndCompanyByIdIn(Collection<Long> ids);

    /** Newest first; the id breaks ties between postings of the same day so the order is stable. */
    @EntityGraph(attributePaths = {"role", "company"})
    List<JobPosting> findAllByOrderByPostedDateDescIdDesc(Limit limit);
}
