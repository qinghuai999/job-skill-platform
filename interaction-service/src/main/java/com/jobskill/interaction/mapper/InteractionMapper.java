package com.jobskill.interaction.mapper;

import com.jobskill.interaction.client.JobSummary;
import com.jobskill.interaction.dto.response.FavouriteJobResponse;
import com.jobskill.interaction.dto.response.FavouriteResponse;
import com.jobskill.interaction.dto.response.HistoryJobResponse;
import com.jobskill.interaction.dto.response.JobSummaryResponse;
import com.jobskill.interaction.entity.BrowsingHistory;
import com.jobskill.interaction.entity.Favourite;
import java.util.List;

/** Builds response bodies from this service's rows and the job data relayed from job-service. */
public final class InteractionMapper {

    private InteractionMapper() {
    }

    public static FavouriteResponse toFavouriteResponse(Favourite favourite) {
        return new FavouriteResponse(favourite.getJobPostingId(), favourite.getCreatedAt());
    }

    public static FavouriteJobResponse toFavouriteJobResponse(Favourite favourite, JobSummary job) {
        return new FavouriteJobResponse(favourite.getJobPostingId(), favourite.getCreatedAt(),
                toJobSummaryResponse(job));
    }

    public static HistoryJobResponse toHistoryJobResponse(BrowsingHistory entry, JobSummary job) {
        return new HistoryJobResponse(entry.getJobPostingId(), entry.getLastViewedAt(), toJobSummaryResponse(job));
    }

    public static JobSummaryResponse toJobSummaryResponse(JobSummary job) {
        // The contract promises an array, so a job that arrives without skills is shown with none
        // rather than passing a null on to the frontend.
        List<JobSummaryResponse.SkillResponse> skills = job.skills() == null ? List.of()
                : job.skills().stream()
                        .map(skill -> new JobSummaryResponse.SkillResponse(skill.id(), skill.name()))
                        .toList();
        return new JobSummaryResponse(job.id(), job.title(), job.roleId(), job.roleName(), job.companyId(),
                job.companyName(), job.location(), job.salaryMin(), job.salaryMax(), job.employmentType(),
                job.postedDate(), skills);
    }
}
