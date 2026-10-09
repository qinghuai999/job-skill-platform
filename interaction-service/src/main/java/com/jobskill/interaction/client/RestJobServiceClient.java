package com.jobskill.interaction.client;

import com.jobskill.interaction.exception.ApiException;
import com.jobskill.interaction.exception.ErrorCode;
import java.net.http.HttpClient;
import java.util.List;
import java.util.StringJoiner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Calls job-service's {@code POST /api/internal/jobs/batch} over HTTP.
 *
 * <p>Every way of not getting a usable answer (no connection, timeout, error status, unreadable body)
 * is reported as the same {@code JOB_SERVICE_UNAVAILABLE} error: the caller of this service can do
 * nothing different about any of them, while the log line records which one it was.
 * The access token is never logged.
 */
@Component
public class RestJobServiceClient implements JobServiceClient {

    private static final Logger log = LoggerFactory.getLogger(RestJobServiceClient.class);

    private static final String BATCH_LOOKUP_PATH = "/api/internal/jobs/batch";
    private static final int MAX_LOGGED_CAUSES = 5;
    private static final ParameterizedTypeReference<List<JobSummary>> JOB_SUMMARIES =
            new ParameterizedTypeReference<>() { };

    private final RestClient restClient;

    public RestJobServiceClient(RestClient.Builder restClientBuilder, JobServiceProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                // job-service is reached over plain HTTP/1.1. Pinning the version stops the JDK client
                // from offering an HTTP/2 upgrade that it would never be granted.
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public List<JobSummary> findJobsByIds(List<Long> jobIds, String accessToken) {
        List<JobSummary> jobs;
        try {
            jobs = restClient.post()
                    .uri(BATCH_LOOKUP_PATH)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(new BatchLookupRequest(jobIds))
                    .retrieve()
                    .body(JOB_SUMMARIES);
        } catch (RestClientResponseException ex) {
            logErrorStatus(ex.getStatusCode().value(), jobIds.size());
            throw unavailable();
        } catch (RestClientException ex) {
            // Connection refused, connect or read timeout, or a 2xx body that is not a JobSummary array.
            log.warn("Batch lookup of {} job(s) on job-service failed: {}", jobIds.size(), causeChain(ex));
            throw unavailable();
        }
        if (jobs == null || jobs.stream().anyMatch(job -> job == null || job.id() == null)) {
            log.warn("Batch lookup of {} job(s) on job-service returned an empty body or a job without an id",
                    jobIds.size());
            throw unavailable();
        }
        return jobs;
    }

    private static void logErrorStatus(int status, int requestedJobs) {
        if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
            // This service has already verified the very token it forwarded, so a rejection is not the
            // caller's fault: the two services disagree about how tokens are verified or who may call
            // the internal endpoint. Answering 401 would wrongly send the user back to the login page.
            log.error("job-service rejected the forwarded access token with HTTP {} during a batch lookup of "
                    + "{} job(s). The token was accepted by this service, so check that both services use "
                    + "the same JWT_SECRET and JWT_ISSUER and that their clocks agree", status, requestedJobs);
            return;
        }
        log.warn("job-service answered HTTP {} to a batch lookup of {} job(s)", status, requestedJobs);
    }

    /**
     * The failure and its causes on one line. That is enough to tell a refused connection from a
     * timeout or a malformed body without writing a stack trace for every request that fails while
     * job-service is down. None of these messages contain request headers.
     */
    private static String causeChain(Throwable failure) {
        StringJoiner chain = new StringJoiner(" <- ");
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_LOGGED_CAUSES; depth++) {
            chain.add(current.toString());
            current = current.getCause();
        }
        return chain.toString();
    }

    private static ApiException unavailable() {
        return new ApiException(ErrorCode.JOB_SERVICE_UNAVAILABLE,
                "Job information is temporarily unavailable. Please try again later");
    }

    /** Request body of the batch lookup: {@code {"ids":[12,45,81]}}. */
    private record BatchLookupRequest(List<Long> ids) {
    }
}
