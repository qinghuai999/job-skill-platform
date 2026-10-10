package com.jobskill.job.service;

import com.jobskill.job.dto.request.JobSearchCriteria;
import com.jobskill.job.dto.response.JobDetailResponse;
import com.jobskill.job.dto.response.JobSummaryResponse;
import com.jobskill.job.dto.response.PageResponse;
import com.jobskill.job.entity.JobPosting;
import com.jobskill.job.entity.Skill;
import com.jobskill.job.exception.ApiException;
import com.jobskill.job.exception.ErrorCode;
import com.jobskill.job.repository.JobPostingRepository;
import com.jobskill.job.repository.JobPostingSpecifications;
import com.jobskill.job.repository.LikePattern;
import com.jobskill.job.repository.SkillRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Read side of job postings: search, recent, detail and the batch lookup.
 *
 * <p>Each method runs a fixed number of statements however many postings it returns: one for the
 * postings with their role and company, one for all their skills, and for the search one count
 * (plus one to resolve the skill name when that filter is used).
 */
@Service
@Transactional(readOnly = true)
public class JobQueryService {

    /** Newest first; the id makes the order total, so paging never repeats or skips a posting. */
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("postedDate"), Sort.Order.desc("id"));

    private final JobPostingRepository jobPostingRepository;
    private final SkillRepository skillRepository;
    private final JobResponseAssembler assembler;

    public JobQueryService(JobPostingRepository jobPostingRepository, SkillRepository skillRepository,
            JobResponseAssembler assembler) {
        this.jobPostingRepository = jobPostingRepository;
        this.skillRepository = skillRepository;
        this.assembler = assembler;
    }

    public PageResponse<JobSummaryResponse> search(JobSearchCriteria criteria, int page, int size) {
        List<Specification<JobPosting>> filters = new ArrayList<>();
        if (StringUtils.hasText(criteria.keyword())) {
            String keyword = criteria.keyword().strip();
            // Resolved up front (the skills table is tiny) so the main query only needs an
            // indexed EXISTS on the link table instead of joining skills for every posting.
            List<Long> skillIds = skillRepository.findIdsByNameContainingWords(
                    LikePattern.wholeWordsIgnoreCase(keyword));
            filters.add(JobPostingSpecifications.keywordMatches(keyword, skillIds));
        }
        if (StringUtils.hasText(criteria.location())) {
            filters.add(JobPostingSpecifications.locationContains(criteria.location().strip()));
        }
        if (StringUtils.hasText(criteria.skill())) {
            // Resolving the name first keeps the main query to a primary-key EXISTS on the link
            // table, and a name that matches no skill cannot match any posting.
            Optional<Skill> skill = skillRepository.findByNameIgnoreCase(criteria.skill().strip());
            if (skill.isEmpty()) {
                return PageResponse.empty(page, size);
            }
            filters.add(JobPostingSpecifications.requiresSkill(skill.get().getId()));
        }
        if (criteria.minSalary() != null) {
            filters.add(JobPostingSpecifications.salaryMinAtLeast(criteria.minSalary()));
        }
        if (criteria.employmentType() != null) {
            filters.add(JobPostingSpecifications.hasEmploymentType(criteria.employmentType()));
        }

        Page<JobPosting> result = jobPostingRepository.findAll(Specification.allOf(filters),
                PageRequest.of(page, size, NEWEST_FIRST));
        return new PageResponse<>(assembler.toSummaries(result.getContent()), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    public List<JobSummaryResponse> findRecent(int limit) {
        return assembler.toSummaries(jobPostingRepository.findAllByOrderByPostedDateDescIdDesc(Limit.of(limit)));
    }

    public JobDetailResponse getById(long id) {
        JobPosting posting = jobPostingRepository.findWithRoleAndCompanyById(id)
                .orElseThrow(() -> jobNotFound(id));
        return assembler.toDetail(posting);
    }

    /** Ids that match no posting are left out; the caller decides what a missing job means. */
    public List<JobSummaryResponse> findByIds(Collection<Long> ids) {
        return assembler.toSummaries(jobPostingRepository.findWithRoleAndCompanyByIdIn(Set.copyOf(ids)));
    }

    static ApiException jobNotFound(long id) {
        return new ApiException(ErrorCode.JOB_NOT_FOUND, "Job posting " + id + " does not exist");
    }
}
