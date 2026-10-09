package com.jobskill.interaction;

import static com.jobskill.interaction.support.JobServiceStubs.tokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.interaction.client.JobServiceClient;
import com.jobskill.interaction.entity.Favourite;
import com.jobskill.interaction.exception.ApiException;
import com.jobskill.interaction.repository.FavouriteRepository;
import com.jobskill.interaction.service.FavouriteService;
import com.jobskill.interaction.support.ConcurrentCalls;
import com.jobskill.interaction.support.IntegrationTest;
import com.jobskill.interaction.support.JobServiceStubs;
import com.jobskill.interaction.support.JobSummaries;
import com.jobskill.interaction.support.JwtTestSupport;
import com.jobskill.interaction.support.MutableClock;
import com.jobskill.interaction.support.TestClockConfiguration;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class FavouriteIntegrationTest {

    private static final String FAVOURITES = "/api/interactions/favourites";
    private static final long ALICE = 101;
    private static final long BOB = 102;
    private static final Instant NOW = TestClockConfiguration.START;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FavouriteRepository favouriteRepository;

    @Autowired
    private FavouriteService favouriteService;

    /** The Mockito mock declared on {@link IntegrationTest}; job-service is never really called. */
    @Autowired
    private JobServiceClient jobServiceClient;

    @Autowired
    private MutableClock clock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void startWithNoFavourites() {
        favouriteRepository.deleteAllInBatch();
        clock.setInstant(NOW);
    }

    @Test
    void addingAFavouriteStoresItAfterOneLookupMadeWithTheCallersToken() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);

        mockMvc.perform(post(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jobId").value(12))
                .andExpect(jsonPath("$.createdAt").value("2026-10-09T10:30:00Z"));

        assertThat(favouriteRepository.findAll()).singleElement().satisfies(favourite -> {
            assertThat(favourite.getUserId()).isEqualTo(ALICE);
            assertThat(favourite.getJobPostingId()).isEqualTo(12L);
            assertThat(favourite.getCreatedAt()).isEqualTo(NOW);
        });
        // Read without JPA, so a write and a read that are wrong by the same offset cannot hide each other:
        // the column must hold the UTC wall-clock time whatever the time zone of the host running the test.
        assertThat(jdbcTemplate.queryForObject("SELECT CAST(created_at AS CHAR) FROM favourites WHERE user_id = ?",
                String.class, ALICE)).isEqualTo("2026-10-09 10:30:00");
        verify(jobServiceClient).findJobsByIds(List.of(12L), tokenOf(bearer));
        verifyNoMoreInteractions(jobServiceClient);
    }

    @Test
    void createdAtIsReturnedAtTheOneSecondResolutionTheDatabaseKeeps() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        // Left to itself MySQL would round 10:30:00.9 up to 10:30:01; the response must equal what is stored.
        clock.setInstant(NOW.plusMillis(900));
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);

        mockMvc.perform(post(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").value("2026-10-09T10:30:00Z"));

        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].createdAt").value("2026-10-09T10:30:00Z"));
    }

    @Test
    void addingTheSameJobTwiceIsAConflict() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);
        mockMvc.perform(post(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated());

        mockMvc.perform(post(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("FAVOURITE_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.path").value(FAVOURITES + "/12"));

        assertThat(favouriteRepository.count()).isEqualTo(1);
    }

    @Test
    void simultaneousAddsOfTheSameJobStoreOneFavouriteAndRejectTheOthers() throws Exception {
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);
        int callers = 8;

        List<String> outcomes = ConcurrentCalls.runSimultaneously(callers, () -> addAsAlice(12));

        assertThat(outcomes).containsOnlyOnce("CREATED");
        assertThat(outcomes).filteredOn("FAVOURITE_ALREADY_EXISTS"::equals).hasSize(callers - 1);
        assertThat(favouriteRepository.count()).isEqualTo(1);
    }

    @Test
    void addsQueuedBehindARemovalOfTheSameFavouriteEndInOneFavouriteAndConflicts() throws Exception {
        // InnoDB's insert deadlock against a real database. While a removal is uncommitted, every add of
        // the same favourite waits for a shared lock on the row. The commit hands that lock to all of them
        // at once, and when two then insert within the same instant each needs a lock the other blocks:
        // all but one become deadlock victims. The service must answer those like any other duplicate.
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);
        save(ALICE, 12, NOW);
        int callers = 8;

        // The inserts overlap closely enough in under half of the rounds, hence several of them. When they
        // do not, a round still checks the plain race; FavouriteServiceTest covers the retry on every run.
        for (int round = 0; round < 5; round++) {
            List<String> outcomes = addSimultaneouslyWhileBeingRemoved(callers, 12);

            assertThat(outcomes).containsOnlyOnce("CREATED");
            assertThat(outcomes).filteredOn("FAVOURITE_ALREADY_EXISTS"::equals).hasSize(callers - 1);
            assertThat(favouriteRepository.count()).isEqualTo(1);
        }
    }

    @Test
    void addingAJobUnknownToJobServiceIsNotFoundAndStoresNothing() throws Exception {
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);

        mockMvc.perform(post(FAVOURITES + "/999")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("JOB_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Job posting 999 does not exist"));

        assertThat(favouriteRepository.count()).isZero();
    }

    @Test
    void addingAnswersServiceUnavailableInTheStandardFormatWhenJobServiceFails() throws Exception {
        JobServiceStubs.isDown(jobServiceClient);

        mockMvc.perform(post(FAVOURITES + "/12")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("JOB_SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value(JobServiceStubs.UNAVAILABLE_MESSAGE))
                .andExpect(jsonPath("$.path").value(FAVOURITES + "/12"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        // Without confirmation that the job exists, nothing may be saved.
        assertThat(favouriteRepository.count()).isZero();
    }

    @Test
    void listIsNewestFirstAndEnrichedThroughExactlyOneBatchCall() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        // Saved out of chronological order and with unordered job ids, so only created_at explains the result.
        save(ALICE, 10, NOW.plus(Duration.ofMinutes(1)));
        save(ALICE, 20, NOW.plus(Duration.ofMinutes(2)));
        save(ALICE, 30, NOW);
        when(jobServiceClient.findJobsByIds(anyList(), anyString()))
                // job-service promises no order: answer in a different one than asked.
                .thenReturn(List.of(JobSummaries.job(30), JobSummaries.jobWithoutSalary(10), JobSummaries.job(20)));

        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].jobId").value(20))
                .andExpect(jsonPath("$[0].createdAt").value("2026-10-09T10:32:00Z"))
                .andExpect(jsonPath("$[0].job.id").value(20))
                .andExpect(jsonPath("$[0].job.title").value("Job 20"))
                .andExpect(jsonPath("$[0].job.roleId").value(1))
                .andExpect(jsonPath("$[0].job.roleName").value("Backend Developer"))
                .andExpect(jsonPath("$[0].job.companyId").value(7))
                .andExpect(jsonPath("$[0].job.companyName").value("ABC Technology"))
                .andExpect(jsonPath("$[0].job.location").value("Sydney"))
                .andExpect(jsonPath("$[0].job.salaryMin").value(110000))
                .andExpect(jsonPath("$[0].job.salaryMax").value(140000))
                .andExpect(jsonPath("$[0].job.employmentType").value("FULL_TIME"))
                .andExpect(jsonPath("$[0].job.postedDate").value("2026-10-01"))
                .andExpect(jsonPath("$[0].job.skills.length()").value(2))
                .andExpect(jsonPath("$[0].job.skills[0].id").value(1))
                .andExpect(jsonPath("$[0].job.skills[0].name").value("Java"))
                .andExpect(jsonPath("$[0].job.skills[1].name").value("Spring Boot"))
                .andExpect(jsonPath("$[1].jobId").value(10))
                .andExpect(jsonPath("$[1].job.id").value(10))
                .andExpect(jsonPath("$[1].job.salaryMin").value(nullValue()))
                .andExpect(jsonPath("$[1].job.salaryMax").value(nullValue()))
                .andExpect(jsonPath("$[1].job.skills.length()").value(0))
                .andExpect(jsonPath("$[2].jobId").value(30))
                .andExpect(jsonPath("$[2].createdAt").value("2026-10-09T10:30:00Z"));

        // The N+1 guard: three favourites, one request carrying all three ids and the caller's token.
        verify(jobServiceClient, times(1)).findJobsByIds(List.of(20L, 10L, 30L), tokenOf(bearer));
        verifyNoMoreInteractions(jobServiceClient);
    }

    @Test
    void listLeavesOutFavouritesWhoseJobIsNoLongerReturnedAndKeepsTheOrderOfTheRest() throws Exception {
        save(ALICE, 11, NOW);
        save(ALICE, 22, NOW.plus(Duration.ofMinutes(1)));
        save(ALICE, 33, NOW.plus(Duration.ofMinutes(2)));
        JobServiceStubs.knowsJobs(jobServiceClient, 11L, 33L);

        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].jobId").value(33))
                .andExpect(jsonPath("$[1].jobId").value(11));

        // Only the answer is filtered. The row stays: one missing lookup does not prove the job is gone for good.
        assertThat(favouriteRepository.count()).isEqualTo(3);
    }

    @Test
    void emptyListMakesNoCallToJobService() throws Exception {
        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void listAnswersServiceUnavailableWhenJobServiceFails() throws Exception {
        save(ALICE, 12, NOW);
        JobServiceStubs.isDown(jobServiceClient);

        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("JOB_SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.path").value(FAVOURITES));
    }

    @Test
    void listIsCappedAtTheHundredNewestWhileIdsReturnsAll() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        // Jobs 1000..1104, each saved one second after the previous one: 1104 is the newest.
        favouriteRepository.saveAll(LongStream.range(0, 105)
                .mapToObj(i -> new Favourite(ALICE, 1000 + i, NOW.plusSeconds(i)))
                .toList());
        JobServiceStubs.knowsEveryJob(jobServiceClient);

        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(100))
                .andExpect(jsonPath("$[0].jobId").value(1104))
                .andExpect(jsonPath("$[99].jobId").value(1005));

        // The cap is applied before the lookup: the single batch call never asks for more than 100 jobs.
        ArgumentCaptor<List<Long>> requestedIds = ArgumentCaptor.captor();
        verify(jobServiceClient, times(1)).findJobsByIds(requestedIds.capture(), anyString());
        assertThat(requestedIds.getValue()).hasSize(100).startsWith(1104L).endsWith(1005L);

        mockMvc.perform(get(FAVOURITES + "/ids").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(105));
    }

    @Test
    void idsEndpointReturnsTheCallersJobIdsWithoutCallingJobService() throws Exception {
        save(ALICE, 81, NOW);
        save(ALICE, 12, NOW.plus(Duration.ofMinutes(1)));
        save(ALICE, 45, NOW.plus(Duration.ofMinutes(2)));
        save(BOB, 7, NOW);

        mockMvc.perform(get(FAVOURITES + "/ids")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(ALICE, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0]").value(12))
                .andExpect(jsonPath("$[1]").value(45))
                .andExpect(jsonPath("$[2]").value(81));

        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void removingAFavouriteIsIdempotent() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");
        save(ALICE, 12, NOW);
        save(ALICE, 45, NOW);

        mockMvc.perform(delete(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        // A job that was never a favourite is answered the same way.
        mockMvc.perform(delete(FAVOURITES + "/777").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());

        assertThat(favouriteRepository.findAll()).extracting(Favourite::getJobPostingId).containsExactly(45L);
        verifyNoInteractions(jobServiceClient);
    }

    @Test
    void aUserNeitherSeesNorRemovesAnotherUsersFavourites() throws Exception {
        String alice = JwtTestSupport.bearer(ALICE, "USER");
        String bob = JwtTestSupport.bearer(BOB, "USER");
        save(ALICE, 12, NOW);
        JobServiceStubs.knowsJobs(jobServiceClient, 12L);

        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(FAVOURITES + "/ids").header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Bob removing "his" favourite for job 12 must not touch Alice's row for the same job.
        mockMvc.perform(delete(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(FAVOURITES + "/ids").header(HttpHeaders.AUTHORIZATION, alice))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0]").value(12));

        // The uniqueness rule is per user: Bob can save a job Alice has already saved.
        mockMvc.perform(post(FAVOURITES + "/12").header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isCreated());
        mockMvc.perform(get(FAVOURITES).header(HttpHeaders.AUTHORIZATION, alice))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].jobId").value(12));
    }

    @Test
    void jobIdMustBeAPositiveNumber() throws Exception {
        String bearer = JwtTestSupport.bearer(ALICE, "USER");

        mockMvc.perform(post(FAVOURITES + "/0").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("jobId"));
        mockMvc.perform(delete(FAVOURITES + "/-5").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        mockMvc.perform(post(FAVOURITES + "/abc").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        verifyNoInteractions(jobServiceClient);
        assertThat(favouriteRepository.count()).isZero();
    }

    private void save(long userId, long jobId, Instant createdAt) {
        favouriteRepository.save(new Favourite(userId, jobId, createdAt));
    }

    /** One racing "add favourite" call, reduced to its outcome so the outcomes of all callers can be compared. */
    private String addAsAlice(long jobId) {
        try {
            favouriteService.addFavourite(ALICE, jobId, "token");
            return "CREATED";
        } catch (ApiException ex) {
            return ex.getErrorCode().name();
        }
    }

    /**
     * Deletes Alice's favourite in a transaction that stays open while the callers start their adds, and
     * commits it only once they have had time to queue up behind it.
     */
    private List<String> addSimultaneouslyWhileBeingRemoved(int callers, long jobId) throws Exception {
        try (Connection removal = dataSource.getConnection()) {
            removal.setAutoCommit(false);
            try (PreparedStatement delete = removal.prepareStatement(
                    "DELETE FROM favourites WHERE user_id = ? AND job_posting_id = ?")) {
                delete.setLong(1, ALICE);
                delete.setLong(2, jobId);
                delete.executeUpdate();
            }
            CompletableFuture<Void> commit = CompletableFuture.runAsync(() -> commit(removal),
                    CompletableFuture.delayedExecutor(200, TimeUnit.MILLISECONDS));

            List<String> outcomes = ConcurrentCalls.runSimultaneously(callers, () -> addAsAlice(jobId));
            commit.get(10, TimeUnit.SECONDS);
            return outcomes;
        }
    }

    private static void commit(Connection connection) {
        try {
            connection.commit();
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
