package com.jobskill.job.config;

/**
 * The Redis keys of the dashboard cache, exactly as listed in docs/API_CONTRACT.md.
 *
 * <p>Each one names a Spring cache that holds a single entry: the result of one parameterless
 * dashboard endpoint. The cache is configured without a key prefix and the entry's key is the cache
 * name itself ({@link #KEY_IS_CACHE_NAME}), so the constant below is the complete key in Redis.
 */
public final class CacheNames {

    public static final String POPULAR_ROLES = "dashboard:popular-roles";
    public static final String TRENDING_ROLES = "dashboard:trending-roles";
    public static final String POPULAR_SKILLS = "dashboard:popular-skills";

    /** SpEL for the {@code key} attribute of the caching annotations: the name of the cache being used. */
    public static final String KEY_IS_CACHE_NAME = "#root.caches[0].name";

    private CacheNames() {
    }
}
