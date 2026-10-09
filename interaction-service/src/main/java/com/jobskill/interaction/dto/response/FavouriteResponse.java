package com.jobskill.interaction.dto.response;

import java.time.Instant;

/** Confirmation that a job was saved as a favourite. */
public record FavouriteResponse(long jobId, Instant createdAt) {
}
