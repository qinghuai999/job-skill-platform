package com.jobskill.job.service;

import com.jobskill.job.dto.request.JobPostingRequest;
import com.jobskill.job.dto.response.JobDetailResponse;
import com.jobskill.job.entity.Company;
import com.jobskill.job.entity.JobPosting;
import com.jobskill.job.entity.JobPostingSkill;
import com.jobskill.job.entity.JobRole;
import com.jobskill.job.entity.Skill;
import com.jobskill.job.exception.ApiException;
import com.jobskill.job.exception.ErrorCode;
import com.jobskill.job.repository.CompanyRepository;
import com.jobskill.job.repository.JobPostingRepository;
import com.jobskill.job.repository.JobPostingSkillRepository;
import com.jobskill.job.repository.JobRoleRepository;
import com.jobskill.job.repository.SkillRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write side of job postings (administrators only; the role check is in {@code SecurityConfig}).
 *
 * <p>A posting spans up to three tables: the posting, its skill links and possibly a new company.
 * Each public method is one transaction, so a failure at any step leaves none of them behind.
 */
@Service
public class JobCommandService {

    private static final Logger log = LoggerFactory.getLogger(JobCommandService.class);

    private final JobPostingRepository jobPostingRepository;
    private final JobPostingSkillRepository jobPostingSkillRepository;
    private final JobRoleRepository jobRoleRepository;
    private final SkillRepository skillRepository;
    private final CompanyRepository companyRepository;
    private final JobResponseAssembler assembler;
    private final ApplicationEventPublisher eventPublisher;

    public JobCommandService(JobPostingRepository jobPostingRepository,
            JobPostingSkillRepository jobPostingSkillRepository, JobRoleRepository jobRoleRepository,
            SkillRepository skillRepository, CompanyRepository companyRepository, JobResponseAssembler assembler,
            ApplicationEventPublisher eventPublisher) {
        this.jobPostingRepository = jobPostingRepository;
        this.jobPostingSkillRepository = jobPostingSkillRepository;
        this.jobRoleRepository = jobRoleRepository;
        this.skillRepository = skillRepository;
        this.companyRepository = companyRepository;
        this.assembler = assembler;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public JobDetailResponse create(JobPostingRequest request) {
        // References are checked before the first INSERT so that an invalid request writes nothing.
        JobRole role = requireRole(request.roleId());
        Set<Long> skillIds = requireSkills(request.skillIds());
        Company company = findOrCreateCompany(request.companyName());

        JobPosting posting = jobPostingRepository.save(new JobPosting(role, company, contentOf(request)));
        addSkillLinks(posting.getId(), skillIds);

        JobDetailResponse created = assembler.toDetail(posting);
        eventPublisher.publishEvent(new JobPostingsChangedEvent(posting.getId()));
        log.info("Created job posting {} for role {} at company {}", posting.getId(), role.getId(), company.getId());
        return created;
    }

    @Transactional
    public JobDetailResponse update(long id, JobPostingRequest request) {
        JobPosting posting = jobPostingRepository.findById(id).orElseThrow(() -> JobQueryService.jobNotFound(id));
        JobRole role = requireRole(request.roleId());
        Set<Long> skillIds = requireSkills(request.skillIds());
        Company company = findOrCreateCompany(request.companyName());

        posting.replaceContent(role, company, contentOf(request));
        // The request carries the complete skill set, so the old links are dropped wholesale and the
        // new ones inserted, rather than diffing the two sets.
        jobPostingSkillRepository.deleteByJobPostingId(id);
        addSkillLinks(id, skillIds);

        JobDetailResponse updated = assembler.toDetail(posting);
        eventPublisher.publishEvent(new JobPostingsChangedEvent(id));
        log.info("Updated job posting {}", id);
        return updated;
    }

    private JobRole requireRole(Long roleId) {
        return jobRoleRepository.findById(roleId).orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_ERROR,
                "roleId " + roleId + " does not refer to an existing job role"));
    }

    /** Returns the distinct skill ids of the request after confirming that each of them exists. */
    private Set<Long> requireSkills(List<Long> requestedIds) {
        Set<Long> distinctIds = new LinkedHashSet<>(requestedIds);
        Set<Long> existingIds = skillRepository.findAllById(distinctIds).stream()
                .map(Skill::getId)
                .collect(Collectors.toSet());
        if (existingIds.size() != distinctIds.size()) {
            List<Long> unknownIds = distinctIds.stream().filter(skillId -> !existingIds.contains(skillId)).toList();
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "skillIds refers to skills that do not exist: " + unknownIds);
        }
        return distinctIds;
    }

    /**
     * An existing company keeps the spelling it was first saved with. Two administrators creating
     * the same new company at the same moment would collide on the unique key and one request would
     * fail and roll back; with a single admin console that is not worth a retry loop.
     */
    private Company findOrCreateCompany(String requestedName) {
        String name = requestedName.strip();
        return companyRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> companyRepository.save(new Company(name)));
    }

    private void addSkillLinks(long jobPostingId, Set<Long> skillIds) {
        jobPostingSkillRepository.saveAll(skillIds.stream()
                .map(skillId -> new JobPostingSkill(jobPostingId, skillId))
                .toList());
    }

    private static JobPosting.Content contentOf(JobPostingRequest request) {
        return new JobPosting.Content(
                request.title().strip(),
                request.location().strip(),
                request.salaryMin(),
                request.salaryMax(),
                request.employmentType(),
                request.postedDate(),
                request.description());
    }
}
