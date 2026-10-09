package com.jobskill.interaction.support;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.jobskill.interaction.client.JobServiceClient;
import com.jobskill.interaction.exception.ApiException;
import com.jobskill.interaction.exception.ErrorCode;
import java.util.List;
import java.util.Set;

/** Scripts the mocked {@link JobServiceClient} to behave like job-service's batch lookup. */
public final class JobServiceStubs {

    public static final String UNAVAILABLE_MESSAGE = "job-service is down";

    private JobServiceStubs() {
    }

    /**
     * job-service has exactly these jobs: of the requested ids it returns the ones it knows and silently
     * omits the rest. The answer is sorted by id, not in request order, because the real endpoint
     * guarantees no order and callers must not depend on one.
     */
    public static void knowsJobs(JobServiceClient jobServiceClient, Long... knownJobIds) {
        Set<Long> known = Set.of(knownJobIds);
        when(jobServiceClient.findJobsByIds(anyList(), anyString())).thenAnswer(invocation -> {
            List<Long> requested = invocation.getArgument(0);
            return requested.stream().filter(known::contains).sorted().map(JobSummaries::job).toList();
        });
    }

    /** Every requested job exists. */
    public static void knowsEveryJob(JobServiceClient jobServiceClient) {
        when(jobServiceClient.findJobsByIds(anyList(), anyString())).thenAnswer(invocation -> {
            List<Long> requested = invocation.getArgument(0);
            return requested.stream().sorted().map(JobSummaries::job).toList();
        });
    }

    /** The client reports what it reports for a refused connection, a timeout or an error status. */
    public static void isDown(JobServiceClient jobServiceClient) {
        when(jobServiceClient.findJobsByIds(anyList(), anyString()))
                .thenThrow(new ApiException(ErrorCode.JOB_SERVICE_UNAVAILABLE, UNAVAILABLE_MESSAGE));
    }

    /** The bare token the client must be handed for a request sent with this {@code Authorization} header. */
    public static String tokenOf(String bearerHeader) {
        return bearerHeader.substring("Bearer ".length());
    }
}
