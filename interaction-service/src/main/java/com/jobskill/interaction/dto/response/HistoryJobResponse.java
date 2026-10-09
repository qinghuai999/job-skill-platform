package com.jobskill.interaction.dto.response;

import java.time.Instant;

/** One entry of the browsing history: when the job was last opened, plus the job data needed to display it. */
public record HistoryJobResponse(long jobId, Instant lastViewedAt, JobSummaryResponse job) {
}
