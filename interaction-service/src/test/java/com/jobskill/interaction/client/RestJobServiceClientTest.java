package com.jobskill.interaction.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jobskill.interaction.exception.ApiException;
import com.jobskill.interaction.exception.ErrorCode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/**
 * Runs the real client against a real HTTP server on an ephemeral port, standing in for job-service.
 * No Spring context and no database: only what goes over the wire and how failures are reported.
 */
@ExtendWith(OutputCaptureExtension.class)
class RestJobServiceClientTest {

    /** Looks nothing like the rest of a log line, so its absence from the captured output is conclusive. */
    private static final String ACCESS_TOKEN = "callers-header.callers-payload.callers-signature";

    private static final Duration GENEROUS_TIMEOUT = Duration.ofSeconds(5);

    private final List<ReceivedRequest> receivedRequests = new CopyOnWriteArrayList<>();
    /** Released when a test ends, so a handler that is stalling on purpose can finish. */
    private final CountDownLatch testFinished = new CountDownLatch(1);

    private HttpServer jobService;
    private volatile int responseStatus = HttpStatus.OK.value();
    private volatile String responseBody = "[]";
    private volatile boolean stallBeforeResponding;

    @BeforeEach
    void startJobService() throws IOException {
        jobService = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jobService.createContext("/", this::handle);
        jobService.start();
    }

    @AfterEach
    void stopJobService() {
        testFinished.countDown();
        jobService.stop(0);
    }

    @Test
    void sendsOneBatchRequestWithTheIdsAndTheForwardedAuthorizationHeader() throws Exception {
        respondWith(200, "[]");

        List<JobSummary> jobs = client().findJobsByIds(List.of(12L, 45L, 81L), ACCESS_TOKEN);

        // An empty array is a valid answer: none of the requested jobs exist.
        assertThat(jobs).isEmpty();
        assertThat(receivedRequests).singleElement().satisfies(request -> {
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.path()).isEqualTo("/api/internal/jobs/batch");
            assertThat(request.authorization()).isEqualTo("Bearer " + ACCESS_TOKEN);
            assertThat(request.contentType()).startsWith("application/json");
        });
        JSONAssert.assertEquals("{\"ids\":[12,45,81]}", receivedRequests.get(0).body(), JSONCompareMode.STRICT);
    }

    @Test
    void parsesJobSummariesWithNestedSkillsAndIgnoresFieldsItDoesNotKnow() {
        // "description", "remote" and the skill's "category" are not part of JobSummary as this service knows it.
        respondWith(200, """
                [
                  {
                    "id": 12,
                    "title": "Backend Developer",
                    "roleId": 1,
                    "roleName": "Backend Developer",
                    "companyId": 7,
                    "companyName": "ABC Technology",
                    "location": "Sydney",
                    "salaryMin": 110000,
                    "salaryMax": 140000,
                    "employmentType": "FULL_TIME",
                    "postedDate": "2026-10-01",
                    "skills": [
                      { "id": 1, "name": "Java", "category": "PROGRAMMING_LANGUAGE" },
                      { "id": 11, "name": "Spring Boot" }
                    ],
                    "description": "Only JobDetail has this field",
                    "remote": { "allowed": true }
                  },
                  {
                    "id": 45,
                    "title": "Data Engineer",
                    "roleId": 3,
                    "roleName": "Data Engineer",
                    "companyId": 9,
                    "companyName": "Data Co",
                    "location": "Melbourne",
                    "salaryMin": null,
                    "salaryMax": null,
                    "employmentType": "SEASONAL",
                    "postedDate": "2026-09-15",
                    "skills": []
                  }
                ]
                """);

        List<JobSummary> jobs = client().findJobsByIds(List.of(12L, 45L, 81L), ACCESS_TOKEN);

        assertThat(jobs).containsExactly(
                new JobSummary(12L, "Backend Developer", 1L, "Backend Developer", 7L, "ABC Technology", "Sydney",
                        new BigDecimal("110000"), new BigDecimal("140000"), "FULL_TIME", LocalDate.of(2026, 10, 1),
                        List.of(new JobSummary.Skill(1L, "Java"), new JobSummary.Skill(11L, "Spring Boot"))),
                // No salary advertised, and an employment type added to job-service after this service was built.
                new JobSummary(45L, "Data Engineer", 3L, "Data Engineer", 9L, "Data Co", "Melbourne",
                        null, null, "SEASONAL", LocalDate.of(2026, 9, 15), List.of()));
    }

    @ParameterizedTest
    @ValueSource(ints = {500, 502, 503, 400, 404})
    void anErrorStatusBecomesJobServiceUnavailable(int status, CapturedOutput output) {
        respondWith(status, "{\"status\":" + status + ",\"error\":\"INTERNAL_ERROR\"}");

        assertJobServiceUnavailable(() -> client().findJobsByIds(List.of(12L, 45L), ACCESS_TOKEN));

        assertThat(output).contains("job-service answered HTTP " + status + " to a batch lookup of 2 job(s)");
        assertThat(output).doesNotContain(ACCESS_TOKEN);
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 403})
    void rejectionOfTheForwardedTokenIsAConfigurationProblemNotACallerError(int status, CapturedOutput output) {
        respondWith(status, "{\"status\":" + status + ",\"error\":\"UNAUTHENTICATED\"}");

        // 503, not 401: the caller's token was valid for this service, so signing in again would not help.
        assertJobServiceUnavailable(() -> client().findJobsByIds(List.of(12L), ACCESS_TOKEN));

        assertThat(output).contains("job-service rejected the forwarded access token with HTTP " + status);
        assertThat(output).contains("JWT_SECRET");
        assertThat(output).doesNotContain(ACCESS_TOKEN);
    }

    @Test
    void aRefusedConnectionBecomesJobServiceUnavailable(CapturedOutput output) {
        RestJobServiceClient client = client();
        // Nothing listens on the port any more, as when job-service is not running.
        jobService.stop(0);

        assertJobServiceUnavailable(() -> client.findJobsByIds(List.of(12L), ACCESS_TOKEN));

        assertThat(output).contains("Batch lookup of 1 job(s) on job-service failed");
        assertThat(output).doesNotContain(ACCESS_TOKEN);
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void aResponseSlowerThanTheReadTimeoutBecomesJobServiceUnavailable(CapturedOutput output) {
        // The server accepts the request and then says nothing until the test is over. If the read
        // timeout were not applied, this call would hang and the @Timeout above would fail the test.
        stallBeforeResponding = true;
        RestJobServiceClient client = client(GENEROUS_TIMEOUT, Duration.ofMillis(300));

        assertJobServiceUnavailable(() -> client.findJobsByIds(List.of(12L), ACCESS_TOKEN));

        assertThat(receivedRequests).hasSize(1);
        assertThat(output).contains("Batch lookup of 1 job(s) on job-service failed");
        assertThat(output).doesNotContain(ACCESS_TOKEN);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<html>an error page from a proxy</html>",
            "{\"content\":[]}",
            "[{\"title\":\"a job without an id\"}]",
            "[{\"id\":12,\"postedDate\":\"yesterday\"}]",
            "null"})
    void aSuccessfulStatusWithABodyThatIsNotAJobSummaryArrayBecomesJobServiceUnavailable(String body) {
        respondWith(200, body);

        assertJobServiceUnavailable(() -> client().findJobsByIds(List.of(12L), ACCESS_TOKEN));
    }

    /**
     * The tests above build the client by hand. This one lets Spring Boot build it the way the running
     * application does: settings bound from {@code app.job-service.*} (ISO-8601 durations as in
     * application.yml) and the auto-configured {@code RestClient.Builder} with Boot's JSON converter.
     */
    @Test
    void worksWhenWiredBySpringBootFromApplicationProperties() {
        respondWith(200, "[{\"id\":12,\"title\":\"Backend Developer\",\"postedDate\":\"2026-10-01\",\"extra\":1}]");

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class,
                        HttpMessageConvertersAutoConfiguration.class, RestClientAutoConfiguration.class))
                .withUserConfiguration(ClientWiring.class)
                .withPropertyValues(
                        "app.job-service.base-url=" + baseUrl(),
                        "app.job-service.connect-timeout=PT2S",
                        "app.job-service.read-timeout=PT3S")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(JobServiceProperties.class)).isEqualTo(
                            new JobServiceProperties(baseUrl(), Duration.ofSeconds(2), Duration.ofSeconds(3)));

                    List<JobSummary> jobs = context.getBean(JobServiceClient.class)
                            .findJobsByIds(List.of(12L), ACCESS_TOKEN);

                    assertThat(jobs).singleElement().satisfies(job -> {
                        assertThat(job.id()).isEqualTo(12L);
                        assertThat(job.title()).isEqualTo("Backend Developer");
                        assertThat(job.postedDate()).isEqualTo(LocalDate.of(2026, 10, 1));
                    });
                    assertThat(receivedRequests).singleElement().satisfies(request -> {
                        assertThat(request.path()).isEqualTo("/api/internal/jobs/batch");
                        assertThat(request.authorization()).isEqualTo("Bearer " + ACCESS_TOKEN);
                        assertThat(request.body()).isEqualTo("{\"ids\":[12]}");
                    });
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(JobServiceProperties.class)
    @Import(RestJobServiceClient.class)
    static class ClientWiring {
    }

    private RestJobServiceClient client() {
        return client(GENEROUS_TIMEOUT, GENEROUS_TIMEOUT);
    }

    private RestJobServiceClient client(Duration connectTimeout, Duration readTimeout) {
        return new RestJobServiceClient(RestClient.builder(),
                new JobServiceProperties(baseUrl(), connectTimeout, readTimeout));
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + jobService.getAddress().getPort();
    }

    private void respondWith(int status, String body) {
        this.responseStatus = status;
        this.responseBody = body;
    }

    private static void assertJobServiceUnavailable(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.JOB_SERVICE_UNAVAILABLE);
            assertThat(ex.getErrorCode().status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            // This message is shown to the end user.
            assertThat(ex.getMessage()).doesNotContain(ACCESS_TOKEN);
        });
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            receivedRequests.add(new ReceivedRequest(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    exchange.getRequestHeaders().getFirst("Content-Type"), body));
            if (stallBeforeResponding) {
                testFinished.await(30, TimeUnit.SECONDS);
            }
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(responseStatus, response.length);
            exchange.getResponseBody().write(response);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private record ReceivedRequest(String method, String path, String authorization, String contentType,
            String body) {
    }
}
