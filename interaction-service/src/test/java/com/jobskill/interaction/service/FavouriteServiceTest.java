package com.jobskill.interaction.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobskill.interaction.client.JobServiceClient;
import com.jobskill.interaction.dto.response.FavouriteResponse;
import com.jobskill.interaction.entity.Favourite;
import com.jobskill.interaction.exception.ApiException;
import com.jobskill.interaction.exception.ErrorCode;
import com.jobskill.interaction.repository.FavouriteRepository;
import com.jobskill.interaction.support.JobSummaries;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * What happens when InnoDB picks the favourite insert as a deadlock victim.
 *
 * <p>FavouriteIntegrationTest provokes that deadlock against real MySQL, but only when two inserts
 * happen to overlap. The repository is scripted here so that the handling is checked on every run.
 * {@link CannotAcquireLockException} is what Spring raises for MySQL's "Deadlock found" error.
 */
class FavouriteServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-09T10:30:00Z");
    private static final long USER = 101;
    private static final long JOB = 12;

    private final FavouriteRepository favouriteRepository = mock(FavouriteRepository.class);
    private final JobServiceClient jobServiceClient = mock(JobServiceClient.class);
    private final FavouriteService favouriteService = new FavouriteService(favouriteRepository,
            new JobLookupService(jobServiceClient), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void jobExists() {
        when(jobServiceClient.findJobsByIds(List.of(JOB), "token")).thenReturn(List.of(JobSummaries.job(JOB)));
    }

    @Test
    void aDeadlockVictimIsRetriedAndReportedAsTheDuplicateItTurnsOutToBe() {
        // The usual course: the request that won the deadlock has stored the favourite by the second attempt.
        when(favouriteRepository.saveAndFlush(any(Favourite.class)))
                .thenThrow(new CannotAcquireLockException("Deadlock found when trying to get lock"))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry '101-12' for key 'uk_user_job'"));

        assertThatThrownBy(() -> favouriteService.addFavourite(USER, JOB, "token"))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FAVOURITE_ALREADY_EXISTS));

        verify(favouriteRepository, times(2)).saveAndFlush(any(Favourite.class));
        // Only the insert is repeated. The job was already confirmed, so job-service is not asked again.
        verify(jobServiceClient, times(1)).findJobsByIds(List.of(JOB), "token");
    }

    @Test
    void aDeadlockVictimIsRetriedAndSucceedsWhenTheFavouriteIsStillMissing() {
        when(favouriteRepository.saveAndFlush(any(Favourite.class)))
                .thenThrow(new CannotAcquireLockException("Deadlock found when trying to get lock"))
                .then(returnsFirstArg());

        FavouriteResponse response = favouriteService.addFavourite(USER, JOB, "token");

        assertThat(response).isEqualTo(new FavouriteResponse(JOB, NOW));
    }

    @Test
    void repeatedDeadlocksAreGivenUpOnInsteadOfBeingRetriedForever() {
        CannotAcquireLockException deadlock = new CannotAcquireLockException("Deadlock found when trying to get lock");
        when(favouriteRepository.saveAndFlush(any(Favourite.class))).thenThrow(deadlock);

        // Surfaces as a 500 through the global handler: at this point something other than a short race is wrong.
        assertThatThrownBy(() -> favouriteService.addFavourite(USER, JOB, "token")).isSameAs(deadlock);

        verify(favouriteRepository, times(3)).saveAndFlush(any(Favourite.class));
    }
}
