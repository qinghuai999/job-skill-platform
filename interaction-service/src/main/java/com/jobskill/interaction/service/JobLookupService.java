package com.jobskill.interaction.service;

import com.jobskill.interaction.client.JobServiceClient;
import com.jobskill.interaction.client.JobSummary;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Fetches the job data that favourites and history need, shared by both so the rules about calling
 * job-service live in one place: all ids go into a single batch call, and nothing is asked for when
 * there is nothing to ask about.
 */
@Service
public class JobLookupService {

    /**
     * Favourites and history lists are capped at this many entries (docs/API_CONTRACT.md). The cap is
     * what guarantees a whole list fits into one batch lookup, which accepts at most 200 ids.
     */
    public static final int MAX_LISTED_ENTRIES = 100;

    private final JobServiceClient jobServiceClient;

    public JobLookupService(JobServiceClient jobServiceClient) {
        this.jobServiceClient = jobServiceClient;
    }

    /**
     * @return the jobs that exist, keyed by id; ids job-service does not know are absent from the map
     */
    public Map<Long, JobSummary> findJobsById(List<Long> jobIds, String accessToken) {
        if (jobIds.isEmpty()) {
            // job-service rejects an empty id list, and an empty favourites or history page needs no job data.
            return Map.of();
        }
        return jobServiceClient.findJobsByIds(jobIds, accessToken).stream()
                // The contract does not promise distinct entries; a repeated job must not fail the request.
                .collect(Collectors.toMap(JobSummary::id, Function.identity(), (first, repeated) -> first));
    }
}
