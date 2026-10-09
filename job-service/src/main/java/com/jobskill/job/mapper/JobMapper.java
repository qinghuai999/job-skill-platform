package com.jobskill.job.mapper;

import com.jobskill.job.dto.response.JobDetailResponse;
import com.jobskill.job.dto.response.JobSummaryResponse;
import com.jobskill.job.dto.response.SkillRefResponse;
import com.jobskill.job.entity.JobPosting;
import java.util.List;

/**
 * Builds the job DTOs. The skills are passed in rather than read from the entity because they are
 * loaded for a whole batch of postings at once; the role and the company must already be fetched.
 */
public final class JobMapper {

    private JobMapper() {
    }

    public static JobSummaryResponse toSummary(JobPosting posting, List<SkillRefResponse> skills) {
        return new JobSummaryResponse(
                posting.getId(),
                posting.getTitle(),
                posting.getRole().getId(),
                posting.getRole().getName(),
                posting.getCompany().getId(),
                posting.getCompany().getName(),
                posting.getLocation(),
                posting.getSalaryMin(),
                posting.getSalaryMax(),
                posting.getEmploymentType(),
                posting.getPostedDate(),
                skills);
    }

    public static JobDetailResponse toDetail(JobPosting posting, List<SkillRefResponse> skills) {
        return new JobDetailResponse(
                posting.getId(),
                posting.getTitle(),
                posting.getRole().getId(),
                posting.getRole().getName(),
                posting.getCompany().getId(),
                posting.getCompany().getName(),
                posting.getLocation(),
                posting.getSalaryMin(),
                posting.getSalaryMax(),
                posting.getEmploymentType(),
                posting.getPostedDate(),
                skills,
                posting.getDescription());
    }
}
