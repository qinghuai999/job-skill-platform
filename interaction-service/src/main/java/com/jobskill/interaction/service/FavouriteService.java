package com.jobskill.interaction.service;

import com.jobskill.interaction.client.JobSummary;
import com.jobskill.interaction.dto.response.FavouriteJobResponse;
import com.jobskill.interaction.dto.response.FavouriteResponse;
import com.jobskill.interaction.entity.Favourite;
import com.jobskill.interaction.exception.ApiException;
import com.jobskill.interaction.exception.ErrorCode;
import com.jobskill.interaction.mapper.InteractionMapper;
import com.jobskill.interaction.repository.FavouriteRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Favourites of the calling user. Every method takes the user id that the controller read from the
 * access token; nothing here can reach another user's rows.
 *
 * <p>The methods that call job-service are deliberately not transactional: a database connection
 * must not be held while waiting on another service.
 */
@Service
public class FavouriteService {

    private static final Logger log = LoggerFactory.getLogger(FavouriteService.class);

    /** One retry settles the deadlock described on {@link #insert}; the margin covers several racing requests. */
    private static final int MAX_INSERT_ATTEMPTS = 3;

    private final FavouriteRepository favouriteRepository;
    private final JobLookupService jobLookupService;
    private final Clock clock;

    public FavouriteService(FavouriteRepository favouriteRepository, JobLookupService jobLookupService,
            Clock clock) {
        this.favouriteRepository = favouriteRepository;
        this.jobLookupService = jobLookupService;
        this.clock = clock;
    }

    public FavouriteResponse addFavourite(long userId, long jobId, String accessToken) {
        // There is no foreign key to job_db, so asking job-service is the only way to avoid saving a
        // favourite for a job that does not exist. The batch endpoint is used with a single id.
        if (!jobLookupService.findJobsById(List.of(jobId), accessToken).containsKey(jobId)) {
            throw new ApiException(ErrorCode.JOB_NOT_FOUND, "Job posting " + jobId + " does not exist");
        }
        Favourite favourite = insert(userId, jobId);
        log.info("User {} added job {} to favourites", userId, jobId);
        return InteractionMapper.toFavouriteResponse(favourite);
    }

    /**
     * Inserts without asking "already a favourite?" first: two simultaneous requests would both pass
     * such a check. The unique key {@code (user_id, job_posting_id)} decides instead, and it is the only
     * constraint this insert can violate, because every column is set here and the table has no foreign keys.
     *
     * <p>InnoDB can also reject the insert as a deadlock victim. That happens when several requests add
     * the same favourite while or just after it is removed: checking for a duplicate, each takes shared
     * locks around the removed row's index entry, and then each needs an exclusive lock there that the
     * others' shared locks block. MySQL's guidance is to run the statement again. The retry finds the
     * winner's row and ends in the duplicate-key branch, so the caller gets the 409 the contract
     * promises instead of a 500.
     */
    private Favourite insert(long userId, long jobId) {
        Instant createdAt = StoredTimestamps.now(clock);
        for (int attempt = 1;; attempt++) {
            try {
                // A new instance per attempt: a failed persist leaves the previous one unusable.
                return favouriteRepository.saveAndFlush(new Favourite(userId, jobId, createdAt));
            } catch (DataIntegrityViolationException ex) {
                throw new ApiException(ErrorCode.FAVOURITE_ALREADY_EXISTS,
                        "Job posting " + jobId + " is already in your favourites");
            } catch (CannotAcquireLockException ex) {
                if (attempt == MAX_INSERT_ATTEMPTS) {
                    throw ex;
                }
                log.debug("Insert of favourite (user {}, job {}) lost a deadlock on attempt {}; trying again",
                        userId, jobId, attempt);
            }
        }
    }

    /**
     * The caller's newest favourites with their job data. However many favourites there are, job-service
     * is called once with all of their ids. Favourites whose job is not in the answer are left out:
     * they could not be displayed.
     */
    public List<FavouriteJobResponse> listFavourites(long userId, String accessToken) {
        List<Favourite> favourites = favouriteRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId,
                Limit.of(JobLookupService.MAX_LISTED_ENTRIES));
        List<Long> jobIds = favourites.stream().map(Favourite::getJobPostingId).toList();
        Map<Long, JobSummary> jobsById = jobLookupService.findJobsById(jobIds, accessToken);
        return favourites.stream()
                .filter(favourite -> jobsById.containsKey(favourite.getJobPostingId()))
                .map(favourite -> InteractionMapper.toFavouriteJobResponse(favourite,
                        jobsById.get(favourite.getJobPostingId())))
                .toList();
    }

    public List<Long> listFavouriteJobIds(long userId) {
        return favouriteRepository.findJobPostingIdsByUserId(userId);
    }

    @Transactional
    public void removeFavourite(long userId, long jobId) {
        if (favouriteRepository.deleteByUserIdAndJobPostingId(userId, jobId) > 0) {
            log.info("User {} removed job {} from favourites", userId, jobId);
        }
    }
}
