package com.jobskill.job.service;

import com.jobskill.job.dto.response.JobDetailResponse;
import com.jobskill.job.dto.response.JobSummaryResponse;
import com.jobskill.job.dto.response.SkillRefResponse;
import com.jobskill.job.entity.JobPosting;
import com.jobskill.job.mapper.JobMapper;
import com.jobskill.job.repository.JobPostingSkillRepository;
import com.jobskill.job.repository.projection.PostingSkill;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Turns postings into response DTOs, adding the skills with exactly one query per call no matter
 * how many postings are passed. Every list, detail and write response goes through here, so the
 * skills of a job are always produced, and ordered, the same way.
 */
@Component
class JobResponseAssembler {

    private final JobPostingSkillRepository jobPostingSkillRepository;

    JobResponseAssembler(JobPostingSkillRepository jobPostingSkillRepository) {
        this.jobPostingSkillRepository = jobPostingSkillRepository;
    }

    /** Keeps the order of {@code postings}. Their role and company must already be loaded. */
    List<JobSummaryResponse> toSummaries(List<JobPosting> postings) {
        Map<Long, List<SkillRefResponse>> skills = skillsByPosting(postings.stream().map(JobPosting::getId).toList());
        return postings.stream()
                .map(posting -> JobMapper.toSummary(posting, skills.getOrDefault(posting.getId(), List.of())))
                .toList();
    }

    JobDetailResponse toDetail(JobPosting posting) {
        List<Long> id = List.of(posting.getId());
        return JobMapper.toDetail(posting, skillsByPosting(id).getOrDefault(posting.getId(), List.of()));
    }

    private Map<Long, List<SkillRefResponse>> skillsByPosting(Collection<Long> jobPostingIds) {
        if (jobPostingIds.isEmpty()) {
            return Map.of();
        }
        // The rows arrive ordered by skill name and grouping keeps that order within each posting.
        return jobPostingSkillRepository.findSkillsOf(jobPostingIds).stream()
                .collect(Collectors.groupingBy(PostingSkill::jobPostingId,
                        Collectors.mapping(row -> new SkillRefResponse(row.skillId(), row.skillName()),
                                Collectors.toList())));
    }
}
