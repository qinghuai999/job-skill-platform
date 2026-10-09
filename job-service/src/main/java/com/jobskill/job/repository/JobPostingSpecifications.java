package com.jobskill.job.repository;

import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.entity.JobPosting;
import com.jobskill.job.entity.JobPostingSkill;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import org.springframework.data.jpa.domain.Specification;

/**
 * The search filters of {@code GET /api/jobs}, one per query parameter. The caller combines the ones
 * that were supplied with AND; a filter that was not supplied adds nothing to the SQL.
 */
public final class JobPostingSpecifications {

    private JobPostingSpecifications() {
    }

    /**
     * Case-insensitive substring match on title, company name or description.
     * Navigating to the company adds an inner join; it cannot duplicate postings because a posting
     * has exactly one company.
     */
    public static Specification<JobPosting> keywordContains(String keyword) {
        String pattern = LikePattern.containsIgnoreCase(keyword);
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, LikePattern.ESCAPE),
                cb.like(cb.lower(root.get("company").get("name")), pattern, LikePattern.ESCAPE),
                cb.like(cb.lower(root.get("description")), pattern, LikePattern.ESCAPE));
    }

    public static Specification<JobPosting> locationContains(String location) {
        String pattern = LikePattern.containsIgnoreCase(location);
        return (root, query, cb) -> cb.like(cb.lower(root.get("location")), pattern, LikePattern.ESCAPE);
    }

    /**
     * Postings that require the skill.
     *
     * <p>Written as EXISTS rather than a join to the link table: a join would need DISTINCT to keep
     * the page and, above all, the total count correct, while EXISTS can only keep or drop a posting.
     * The subquery is a primary-key lookup on (job_posting_id, skill_id).
     */
    public static Specification<JobPosting> requiresSkill(long skillId) {
        return (root, query, cb) -> {
            Subquery<Integer> link = query.subquery(Integer.class);
            Root<JobPostingSkill> linkRoot = link.from(JobPostingSkill.class);
            link.select(cb.literal(1)).where(
                    cb.equal(linkRoot.get("id").get("jobPostingId"), root.get("id")),
                    cb.equal(linkRoot.get("id").get("skillId"), skillId));
            return cb.exists(link);
        };
    }

    /**
     * Postings whose advertised minimum salary is at least the given amount. A posting without a
     * salary has NULL there, the comparison is then not true, and the posting is excluded as the
     * contract requires.
     */
    public static Specification<JobPosting> salaryMinAtLeast(BigDecimal minSalary) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("salaryMin"), minSalary);
    }

    public static Specification<JobPosting> hasEmploymentType(EmploymentType employmentType) {
        return (root, query, cb) -> cb.equal(root.get("employmentType"), employmentType);
    }
}
