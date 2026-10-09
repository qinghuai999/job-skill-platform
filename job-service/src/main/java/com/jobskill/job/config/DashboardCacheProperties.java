package com.jobskill.job.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param ttl how long a cached dashboard result may be served before it is recomputed from MySQL.
 *            Writes through the API evict the cache immediately; the TTL bounds staleness for
 *            everything else (direct database changes, the date rolling over for trending roles).
 */
@ConfigurationProperties(prefix = "app.cache.dashboard")
public record DashboardCacheProperties(@DefaultValue("PT5M") Duration ttl) {

    public DashboardCacheProperties {
        // Redis reads a zero TTL as "never expires", which would silently turn the cache permanent.
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("app.cache.dashboard.ttl must be a positive duration");
        }
    }
}
