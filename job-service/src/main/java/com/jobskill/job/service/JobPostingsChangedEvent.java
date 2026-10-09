package com.jobskill.job.service;

/**
 * Published inside the transaction that creates or updates a job posting. Anything derived from the
 * postings (today: the cached dashboard analytics) reacts to it once that transaction has committed.
 */
public record JobPostingsChangedEvent(long jobPostingId) {
}
