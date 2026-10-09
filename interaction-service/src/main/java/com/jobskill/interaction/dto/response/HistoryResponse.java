package com.jobskill.interaction.dto.response;

import java.time.Instant;

/** Confirmation that a view was recorded, with the time now stored for it. */
public record HistoryResponse(long jobId, Instant lastViewedAt) {
}
