package com.jobskill.job.repository;

import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.entity.JobPosting;
import com.jobskill.job.entity.JobPostingSkill;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * The search filters of {@code GET /api/jobs}, one per query parameter. The caller combines the ones
 * that were supplied with AND; a filter that was not supplied adds nothing to the SQL.
 */
public final class JobPostingSpecifications {

    private JobPostingSpecifications() {
    }

    /** Characters that separate words in a title or company name, besides the space itself. */
    private static final List<String> WORD_SEPARATORS = List.of("(", "-", "/");

    /**
     * The free-text keyword filter. A posting matches when a word in its title or in its company
     * name starts with the keyword, or when it requires one of the given skills.
     *
     * <p>Matching is by word, never inside a word: a plain substring match made short keywords
     * useless ("ai" matched "Retail" and "maintain"). The description is deliberately not searched
     * for the same reason; what a posting is about is carried by its title and its skills.
     *
     * <p>Navigating to the company adds an inner join; it cannot duplicate postings because a posting
     * has exactly one company.
     *
     * @param skillIds skills whose name contains the keyword as whole words, resolved by the caller;
     *                 may be empty
     */
    public static Specification<JobPosting> keywordMatches(String keyword, Collection<Long> skillIds) {
        String pattern = LikePattern.wordPrefixIgnoreCase(keyword);
        return (root, query, cb) -> {
            List<Predicate> alternatives = new ArrayList<>();
            alternatives.add(cb.like(words(cb, root.get("title")), pattern, LikePattern.ESCAPE));
            alternatives.add(cb.like(words(cb, root.get("company").get("name")), pattern, LikePattern.ESCAPE));
            if (!skillIds.isEmpty()) {
                alternatives.add(requiresAnySkill(root, query, cb, skillIds));
            }
            return cb.or(alternatives.toArray(Predicate[]::new));
        };
    }

    /**
     * The text in lower case with every word preceded by exactly one space, which is the form
     * {@link LikePattern#wordPrefixIgnoreCase(String)} expects: "Software Engineer (Java)" becomes
     * " software engineer  java)".
     */
    private static Expression<String> words(CriteriaBuilder cb, Expression<String> text) {
        Expression<String> normalised = cb.lower(text);
        for (String separator : WORD_SEPARATORS) {
            normalised = cb.function("replace", String.class, normalised, cb.literal(separator), cb.literal(" "));
        }
        return cb.concat(" ", normalised);
    }

    public static Specification<JobPosting> locationContains(String location) {
        String pattern = LikePattern.containsIgnoreCase(location);
        return (root, query, cb) -> cb.like(cb.lower(root.get("location")), pattern, LikePattern.ESCAPE);
    }

    /** Postings that require the skill. */
    public static Specification<JobPosting> requiresSkill(long skillId) {
        return (root, query, cb) -> requiresAnySkill(root, query, cb, List.of(skillId));
    }

    /**
     * True for postings that require at least one of the skills.
     *
     * <p>Written as EXISTS rather than a join to the link table: a join would need DISTINCT to keep
     * the page and, above all, the total count correct, while EXISTS can only keep or drop a posting.
     * The subquery is a primary-key lookup on (job_posting_id, skill_id).
     */
    private static Predicate requiresAnySkill(Root<JobPosting> root, CriteriaQuery<?> query, CriteriaBuilder cb,
            Collection<Long> skillIds) {
        Subquery<Integer> link = query.subquery(Integer.class);
        Root<JobPostingSkill> linkRoot = link.from(JobPostingSkill.class);
        link.select(cb.literal(1)).where(
                cb.equal(linkRoot.get("id").get("jobPostingId"), root.get("id")),
                linkRoot.get("id").get("skillId").in(skillIds));
        return cb.exists(link);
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
