package com.jobskill.job;

import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.jobskill.job.support.FixedClockConfiguration;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JobRequestBody;
import com.jobskill.job.support.JwtTestSupport;
import com.jobskill.job.support.MySqlOnlyTestcontainersConfiguration;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Redis is a cache, not a dependency: with Redis unreachable every dashboard endpoint and every job
 * write must still work, served from MySQL alone.
 *
 * <p>The outage is simulated by a separate application context whose Redis address is a local port
 * nothing listens on, so connections are refused the way they are when Redis is down. The Redis
 * container shared by the other integration tests is never stopped. The caching setup is the
 * production one, unchanged: same cache manager, same annotations, same error handler.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({MySqlOnlyTestcontainersConfiguration.class, FixedClockConfiguration.class, JobFixtures.class})
@ExtendWith(OutputCaptureExtension.class)
class RedisUnavailableIntegrationTest {

    private static final String USER = JwtTestSupport.bearer(1, "USER");
    private static final String ADMIN = JwtTestSupport.bearer(99, "ADMIN");

    private static final int CLOSED_PORT = findClosedPort();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    @Autowired
    private StringRedisTemplate redis;

    @DynamicPropertySource
    static void pointRedisAtAClosedPort(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", () -> "127.0.0.1");
        registry.add("spring.data.redis.port", () -> CLOSED_PORT);
    }

    @BeforeEach
    void cleanUp() {
        // Database only: there is no Redis to clean.
        fixtures.clearDatabase();
    }

    /** Guards the other tests in this class against passing for the wrong reason. */
    @Test
    void redisReallyIsUnreachableInThisContext() {
        assertThatThrownBy(() -> redis.opsForValue().get("any-key"))
                .isInstanceOf(RedisConnectionFailureException.class);
    }

    @Test
    void dashboardEndpointsAnswerFromMySql(CapturedOutput output) throws Exception {
        fixtures.jobsPostedDaysAgo(3, ROLE_DATA_ENGINEER, 5, SKILL_PYTHON, SKILL_SQL);     // current period
        fixtures.jobsPostedDaysAgo(2, ROLE_DATA_ENGINEER, 45, SKILL_PYTHON);               // previous period
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 5, SKILL_JAVA);

        getJson("/api/roles/popular")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].roleName", contains("Data Engineer", "Backend Developer")))
                .andExpect(jsonPath("$[*].jobCount", contains(5, 1)));
        getJson("/api/roles/trending")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].roleName", contains("Backend Developer", "Data Engineer")))
                .andExpect(jsonPath("$[0].isNew").value(true))
                .andExpect(jsonPath("$[1].currentCount").value(3))
                .andExpect(jsonPath("$[1].previousCount").value(2))
                .andExpect(jsonPath("$[1].growthRate").value(0.5));
        getJson("/api/skills/popular")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].skillName", contains("Python", "SQL", "Java")))
                .andExpect(jsonPath("$[*].jobCount", contains(5, 3, 1)));

        // The cache was attempted and failed on both the read and the write of every endpoint ...
        for (String key : List.of("dashboard:popular-roles", "dashboard:trending-roles", "dashboard:popular-skills")) {
            assertThat(output).contains("Cache GET on '" + key + "' failed, continuing with MySQL only");
            assertThat(output).contains("Cache PUT on '" + key + "' failed, continuing with MySQL only");
        }
        // ... which is reported in one line each, without stack traces.
        assertThat(output.getAll()).doesNotContain("\tat ");

        // Nothing was cached anywhere: a change in MySQL shows up on the very next call.
        fixtures.jobsPostedDaysAgo(6, ROLE_BACKEND, 5, SKILL_JAVA);
        getJson("/api/roles/popular")
                .andExpect(jsonPath("$[*].roleName", contains("Backend Developer", "Data Engineer")))
                .andExpect(jsonPath("$[*].jobCount", contains(7, 5)));
    }

    @Test
    void jobCreateAndUpdateSucceedAndAreCommittedAlthoughTheEvictionFails(CapturedOutput output) throws Exception {
        String created = mockMvc.perform(post("/api/jobs").header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JobRequestBody.valid().with("roleId", ROLE_BACKEND).with("postedDate", "2026-06-28")
                                .with("companyName", "Hooli").with("skillIds", List.of(SKILL_JAVA)).json()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyName").value("Hooli"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        assertThat(fixtures.countJobs()).isEqualTo(1);
        assertThat(fixtures.countCompanies()).isEqualTo(1);
        assertThat(fixtures.skillIdsOf(id)).containsExactly(SKILL_JAVA);
        for (String key : List.of("dashboard:popular-roles", "dashboard:trending-roles", "dashboard:popular-skills")) {
            assertThat(output).contains("Cache EVICT on '" + key + "' failed, continuing with MySQL only");
        }

        mockMvc.perform(put("/api/jobs/" + id).header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JobRequestBody.valid().with("roleId", ROLE_DATA_ENGINEER)
                                .with("title", "Data Engineer").with("postedDate", "2026-06-28")
                                .with("skillIds", List.of(SKILL_PYTHON, SKILL_SQL)).json()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Data Engineer"));

        assertThat(fixtures.skillIdsOf(id)).containsExactly(SKILL_PYTHON, SKILL_SQL);
        getJson("/api/jobs/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleName").value("Data Engineer"));
        // The dashboard reflects the committed write.
        getJson("/api/roles/popular")
                .andExpect(jsonPath("$[*].roleName", contains("Data Engineer")))
                .andExpect(jsonPath("$[0].jobCount").value(1));
        assertThat(output.getAll()).doesNotContain("\tat ");
    }

    @Test
    void healthStaysUpBecauseRedisIsNotPartOfIt() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private ResultActions getJson(String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, USER));
    }

    /** A port that was free a moment ago; nothing listens on it, so connecting is refused immediately. */
    private static int findClosedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
