package com.jobskill.job.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.core.NestedExceptionUtils;

/**
 * Makes the cache fail open.
 *
 * <p>Spring's default handler rethrows, which would turn a Redis outage into HTTP 500 on the
 * dashboard and on every job write. Redis only holds copies of data that MySQL can recompute, so
 * here a failed read is treated as a cache miss and a failed write or eviction is skipped: the
 * caller always gets its answer from MySQL. The worst consequence is a dashboard that stays stale
 * until the entry's TTL expires because an eviction did not reach Redis.
 *
 * <p>This also covers an entry that can no longer be deserialized, for example one written by an
 * older version of a response DTO: it is recomputed and overwritten.
 */
public class LoggingCacheErrorHandler implements CacheErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(LoggingCacheErrorHandler.class);

    @Override
    public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
        warn("GET", cache, exception);
    }

    @Override
    public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
        warn("PUT", cache, exception);
    }

    @Override
    public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
        warn("EVICT", cache, exception);
    }

    @Override
    public void handleCacheClearError(RuntimeException exception, Cache cache) {
        warn("CLEAR", cache, exception);
    }

    /**
     * One line per failure and no stack trace: during an outage this runs on every dashboard
     * request, and the root cause ("Connection refused", "Command timed out") says all there is to say.
     */
    private static void warn(String operation, Cache cache, RuntimeException exception) {
        Throwable rootCause = NestedExceptionUtils.getMostSpecificCause(exception);
        log.warn("Cache {} on '{}' failed, continuing with MySQL only: {}: {}",
                operation, cache.getName(), rootCause.getClass().getSimpleName(), rootCause.getMessage());
    }
}
