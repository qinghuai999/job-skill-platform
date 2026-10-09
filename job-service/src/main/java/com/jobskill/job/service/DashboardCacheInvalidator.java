package com.jobskill.job.service;

import com.jobskill.job.config.CacheNames;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Drops the cached dashboard results when job postings change, so an administrator sees the effect
 * of an edit immediately instead of after the TTL.
 *
 * <p>The eviction waits for the commit on purpose. Evicting inside the transaction would let a
 * concurrent dashboard request recompute the result from the not-yet-committed (old) data and cache
 * it again for a full TTL. Running after the commit also means a Redis problem can no longer roll
 * the write back; and since the eviction goes through the caching annotations, such a problem ends
 * in the {@code CacheErrorHandler} (logged) rather than in the administrator's response.
 */
@Component
public class DashboardCacheInvalidator {

    private static final Logger log = LoggerFactory.getLogger(DashboardCacheInvalidator.class);

    // The method body is only a log line: the three @CacheEvict annotations do the work.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.POPULAR_ROLES, key = CacheNames.KEY_IS_CACHE_NAME),
            @CacheEvict(cacheNames = CacheNames.TRENDING_ROLES, key = CacheNames.KEY_IS_CACHE_NAME),
            @CacheEvict(cacheNames = CacheNames.POPULAR_SKILLS, key = CacheNames.KEY_IS_CACHE_NAME)
    })
    public void evictDashboardCaches(JobPostingsChangedEvent event) {
        log.debug("Evicting dashboard caches after a change to job posting {}", event.jobPostingId());
    }
}
