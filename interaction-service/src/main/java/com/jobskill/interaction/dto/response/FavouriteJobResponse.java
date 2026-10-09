package com.jobskill.interaction.dto.response;

import java.time.Instant;

/** One entry of the favourites list: when the job was saved, plus the job data needed to display it. */
public record FavouriteJobResponse(long jobId, Instant createdAt, JobSummaryResponse job) {
}
