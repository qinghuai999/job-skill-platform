package com.jobskill.interaction.service;

import com.jobskill.interaction.client.JobSummary;
import com.jobskill.interaction.dto.response.HistoryJobResponse;
import com.jobskill.interaction.dto.response.HistoryResponse;
import com.jobskill.interaction.entity.BrowsingHistory;
import com.jobskill.interaction.mapper.InteractionMapper;
import com.jobskill.interaction.repository.BrowsingHistoryRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Browsing history of the calling user: at most one entry per job, carrying the time of the latest view.
 * As in {@link FavouriteService}, the user id always comes from the access token.
 */
@Service
public class BrowsingHistoryService {

    private static final Logger log = LoggerFactory.getLogger(BrowsingHistoryService.class);

    private final BrowsingHistoryRepository browsingHistoryRepository;
    private final JobLookupService jobLookupService;
    private final Clock clock;

    public BrowsingHistoryService(BrowsingHistoryRepository browsingHistoryRepository,
            JobLookupService jobLookupService, Clock clock) {
        this.browsingHistoryRepository = browsingHistoryRepository;
        this.jobLookupService = jobLookupService;
        this.clock = clock;
    }

    /**
     * Unlike adding a favourite, this does not ask job-service whether the job exists: a view is
     * recorded on every job page load and must stay one cheap statement that works even while
     * job-service is down. An entry for a job that does not exist is simply never listed.
     */
    @Transactional
    public HistoryResponse recordView(long userId, long jobId) {
        Instant viewedAt = StoredTimestamps.now(clock);
        browsingHistoryRepository.upsertView(userId, jobId, viewedAt);
        log.debug("User {} viewed job {}", userId, jobId);
        // The upsert stores exactly this value on both of its branches, so reading the row back would
        // only add a query to the busiest write of the service.
        return new HistoryResponse(jobId, viewedAt);
    }

    /**
     * The caller's most recently viewed jobs with their job data: one batch call for all of them, and
     * entries whose job is not in the answer are left out. Not transactional, so no database
     * connection is held while waiting on job-service.
     */
    public List<HistoryJobResponse> listHistory(long userId, String accessToken) {
        List<BrowsingHistory> entries = browsingHistoryRepository.findByUserIdOrderByLastViewedAtDescIdDesc(userId,
                Limit.of(JobLookupService.MAX_LISTED_ENTRIES));
        List<Long> jobIds = entries.stream().map(BrowsingHistory::getJobPostingId).toList();
        Map<Long, JobSummary> jobsById = jobLookupService.findJobsById(jobIds, accessToken);
        return entries.stream()
                .filter(entry -> jobsById.containsKey(entry.getJobPostingId()))
                .map(entry -> InteractionMapper.toHistoryJobResponse(entry, jobsById.get(entry.getJobPostingId())))
                .toList();
    }

    @Transactional
    public void removeEntry(long userId, long jobId) {
        browsingHistoryRepository.deleteByUserIdAndJobPostingId(userId, jobId);
    }
}
