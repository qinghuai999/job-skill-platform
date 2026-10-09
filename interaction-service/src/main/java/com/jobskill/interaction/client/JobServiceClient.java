package com.jobskill.interaction.client;

import com.jobskill.interaction.exception.ApiException;
import java.util.List;

/**
 * The only way this service obtains job data.
 *
 * <p>Job postings live in job_db, which belongs to job-service. This service stores job ids only and
 * must never read that schema, so everything displayable about a job arrives through this interface.
 * It is an interface so the business logic can be tested without a running job-service.
 */
public interface JobServiceClient {

    /**
     * Looks up many jobs with one request. Callers must pass every id they need in a single call:
     * one call per job would turn a list of favourites into an N+1 chain of HTTP requests.
     *
     * @param jobIds      the ids to look up; 1 to 200 entries, as required by job-service
     * @param accessToken the caller's own access token (the bare token, without the {@code Bearer} prefix).
     *                    It is forwarded so job-service authenticates the end user itself and no
     *                    separate service credential has to exist
     * @return the jobs that exist, in no particular order; ids unknown to job-service are simply absent
     * @throws ApiException with {@code JOB_SERVICE_UNAVAILABLE} whenever no valid answer was obtained
     */
    List<JobSummary> findJobsByIds(List<Long> jobIds, String accessToken);
}
