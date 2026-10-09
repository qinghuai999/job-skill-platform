package com.jobskill.interaction;

import static com.jobskill.interaction.support.JobServiceStubs.tokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.interaction.client.JobServiceClient;
import com.jobskill.interaction.dto.response.HistoryResponse;
import com.jobskill.interaction.entity.BrowsingHistory;
import com.jobskill.interaction.repository.BrowsingHistoryRepository;
import com.jobskill.interaction.service.BrowsingHistoryService;
import com.jobskill.interaction.support.ConcurrentCalls;
import com.jobskill.interaction.support.IntegrationTest;
import com.jobskill.interaction.support.JobServiceStubs;
import com.jobskill.interaction.support.JwtTestSupport;
import com.jobskill.interaction.support.MutableClock;
import com.jobskill.interaction.support.TestClockConfiguration;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class BrowsingHistoryIntegrationTest {

    private static final String HISTORY = "/api/interactions/history";
    private static final long ALICE = 201;
    private static final long BOB = 202;
    private static final Instant NOW = TestClockConfiguration.START;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BrowsingHistoryRepository browsingHistoryRepository;

    @Autowired
    private BrowsingHistoryService browsingHistoryService;

    /** The Mockito mock declared on {@link IntegrationTest}; job-service is never really called. */
    @Autowired
    private JobServiceClient jobServiceClient;

    @Autowired
    private MutableClock clock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void startWithNoHistory() {
        browsingHistoryRepository.deleteAllInBatch();
        clock.setInstant(NOW);
    }

    @Test
    void firstViewInsertsAnEntryWithoutAskingJobService() throws Exception {
        mockMvc.perform(post(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(12))
                .andExpect(jsonPath("$.lastViewedAt").value("2026-10-09T10:30:00Z"));

        assertThat(browsingHistoryRepository.findAll()).singleElement().satisfies(entry -> {
            assertThat(entry.getUserId()).isEqualTo(ALICE);
            assertThat(entry.getJobPostingId()).isEqualTo(12L);
            assertThat(entry.getLastViewedAt()).isEqualTo(NOW);
        });
        // Read without JPA: the native upsert binds its timestamp differently from an entity insert, and
        // the column must hold the UTC wall-clock time whatever the time zone of the host running the test.
        assertThat(jdbcTemplate.queryForObject(
                "SELECT CAST(last_viewed_at AS CHAR) FROM browsing_history WHERE user_id = ?", String.class, ALICE))
                .isEqualTo("2026-10-09 10:30:00");
        // A view is recorded even for an id job-service was never asked about, and even while it is down.
        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void repeatViewKeepsASingleEntryAndMovesLastViewedAtForward() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        mockMvc.perform(post(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());
        Long idOfFirstView = browsingHistoryRepository.findAll().get(0).getId();

        clock.advance(Duration.ofMinutes(5));
        mockMvc.perform(post(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(12))
                .andExpect(jsonPath("$.lastViewedAt").value("2026-10-09T10:35:00Z"));

        assertThat(browsingHistoryRepository.findAll()).singleElement().satisfies(entry -> {
            // Same row, refreshed: the upsert took its update branch rather than replacing the row.
            assertThat(entry.getId()).isEqualTo(idOfFirstView);
            assertThat(entry.getLastViewedAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        });
    }

    @Test
    void simultaneousViewsOfTheSameJobAllSucceedAndLeaveOneEntry() throws Exception {
        List<HistoryResponse> responses = ConcurrentCalls.runSimultaneously(8,
                () -> browsingHistoryService.recordView(ALICE, 12));

        assertThat(responses).hasSize(8).allSatisfy(response -> assertThat(response.lastViewedAt()).isEqualTo(NOW));
        assertThat(browsingHistoryRepository.count()).isEqualTo(1);
    }

    @Test
    void lastViewedAtIsReturnedAtTheOneSecondResolutionTheDatabaseKeeps() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        // Left to itself MySQL would round 10:30:00.9 up to 10:30:01; the response must equal what is stored.
        clock.setInstant(NOW.plusMillis(900));
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);

        mockMvc.perform(post(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastViewedAt").value("2026-10-09T10:30:00Z"));

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lastViewedAt").value("2026-10-09T10:30:00Z"));
    }

    @Test
    void listIsMostRecentlyViewedFirstAndEnrichedThroughExactlyOneBatchCall() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        viewAt(ALICE, 11, NOW);
        viewAt(ALICE, 22, NOW.plus(Duration.ofMinutes(1)));
        viewAt(ALICE, 33, NOW.plus(Duration.ofMinutes(2)));
        // Viewing the oldest entry again moves it to the top instead of adding a second entry.
        viewAt(ALICE, 11, NOW.plus(Duration.ofMinutes(3)));
        JobServiceStubs.knowsEveryJob(jobServiceClient);

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].jobId").value(11))
                .andExpect(jsonPath("$[0].lastViewedAt").value("2026-10-09T10:33:00Z"))
                .andExpect(jsonPath("$[0].job.id").value(11))
                .andExpect(jsonPath("$[0].job.title").value("Job 11"))
                .andExpect(jsonPath("$[0].job.companyName").value("ABC Technology"))
                .andExpect(jsonPath("$[0].job.postedDate").value("2026-10-01"))
                .andExpect(jsonPath("$[0].job.skills[0].name").value("Java"))
                .andExpect(jsonPath("$[1].jobId").value(33))
                .andExpect(jsonPath("$[1].lastViewedAt").value("2026-10-09T10:32:00Z"))
                .andExpect(jsonPath("$[1].job.id").value(33))
                .andExpect(jsonPath("$[2].jobId").value(22))
                .andExpect(jsonPath("$[2].job.id").value(22));

        // The N+1 guard: three entries, one request carrying all three ids and the caller's token.
        verify(jobServiceClient, times(1)).findJobsByIds(List.of(11L, 33L, 22L), tokenOf(bearer));
        verifyNoMoreInteractions(jobServiceClient);
    }

    @Test
    void listLeavesOutEntriesWhoseJobIsNotReturnedAndKeepsTheOrderOfTheRest() throws Exception {
        viewAt(ALICE, 11, NOW);
        // Views are not validated against job-service, so an entry can point at a job that does not exist.
        viewAt(ALICE, 999, NOW.plus(Duration.ofMinutes(1)));
        viewAt(ALICE, 33, NOW.plus(Duration.ofMinutes(2)));
        JobServiceStubs.knowsJobs(jobServiceClient, 11L, 33L);

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].jobId").value(33))
                .andExpect(jsonPath("$[1].jobId").value(11));
    }

    @Test
    void emptyHistoryMakesNoCallToJobService() throws Exception {
        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void listAnswersServiceUnavailableInTheStandardFormatWhenJobServiceFails() throws Exception {
        viewAt(ALICE, 12, NOW);
        JobServiceStubs.isDown(jobServiceClient);

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("JOB_SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value(JobServiceStubs.UNAVAILABLE_MESSAGE))
                .andExpect(jsonPath("$.path").value(HISTORY))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void listIsCappedAtTheHundredMostRecentViews() throws Exception {
        // Jobs 2000..2104, each viewed one second after the previous one: 2104 is the most recent.
        for (int i = 0; i < 105; i++) {
            viewAt(ALICE, 2000 + i, NOW.plusSeconds(i));
        }
        JobServiceStubs.knowsEveryJob(jobServiceClient);

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(100))
                .andExpect(jsonPath("$[0].jobId").value(2104))
                .andExpect(jsonPath("$[99].jobId").value(2005));

        // The cap is applied before the lookup: the single batch call never asks for more than 100 jobs.
        ArgumentCaptor<List<Long>> requestedIds = ArgumentCaptor.captor();
        verify(jobServiceClient, times(1)).findJobsByIds(requestedIds.capture(), anyString());
        assertThat(requestedIds.getValue()).hasSize(100).startsWith(2104L).endsWith(2005L);
        // Older entries are only hidden from the list, not deleted.
        assertThat(browsingHistoryRepository.count()).isEqualTo(105);
    }

    @Test
    void removingAnEntryIsIdempotent() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        viewAt(ALICE, 12, NOW);
        viewAt(ALICE, 45, NOW);

        mockMvc.perform(delete(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        // A job that was never viewed is answered the same way.
        mockMvc.perform(delete(HISTORY + "/777").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());

        assertThat(browsingHistoryRepository.findAll()).extracting(BrowsingHistory::getJobPostingId)
                .containsExactly(45L);
        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void aUserNeitherSeesNorRemovesAnotherUsersHistory() throws Exception {
        String alice = JwtTestSupport.bearer(ALICE, "USER");
        String bob = JwtTestSupport.bearer(BOB, "USER");
        viewAt(ALICE, 12, NOW);
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Bob removing job 12 from "his" history must not touch Alice's entry for the same job.
        mockMvc.perform(delete(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNoContent());

        // Bob viewing the job later creates his own entry and leaves Alice's timestamp alone.
        clock.advance(Duration.ofMinutes(10));
        mockMvc.perform(post(HISTORY + "/12").header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isOk());

        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].jobId").value(12))
                .andExpect(jsonPath("$[0].lastViewedAt").value("2026-10-09T10:30:00Z"));
        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lastViewedAt").value("2026-10-09T10:40:00Z"));
        assertThat(browsingHistoryRepository.count()).isEqualTo(2);
    }

    @Test
    void jobIdMustBeAPositiveNumber() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");

        mockMvc.perform(post(HISTORY + "/0").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("jobId"));
        mockMvc.perform(delete(HISTORY + "/-5").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        assertThat(browsingHistoryRepository.count()).isZero();
    }

    /** Records a view at a chosen time through the real upsert, as a request arriving then would. */
    private void viewAt(long userId, long jobId, Instant viewedAt) {
        clock.setInstant(viewedAt);
        browsingHistoryService.recordView(userId, jobId);
    }
}
