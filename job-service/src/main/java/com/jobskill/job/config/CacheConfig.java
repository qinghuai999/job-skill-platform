package com.jobskill.job.config;

import com.jobskill.job.dto.response.PopularRoleResponse;
import com.jobskill.job.dto.response.PopularSkillResponse;
import com.jobskill.job.dto.response.TrendingRoleResponse;
import java.time.Duration;
import java.util.List;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Redis as a read-through cache for the three dashboard analytics results.
 *
 * <p>Deliberate choices:
 * <ul>
 *   <li>Values are stored as plain JSON arrays of the response records, readable with
 *       {@code redis-cli} and independent of Java class names. Because such JSON carries no type
 *       information, every cache gets a serializer that knows its exact value type; a generic JSON
 *       serializer would hand back lists of maps instead of lists of records.</li>
 *   <li>Only the three named caches exist. A typo in a cache name fails loudly instead of creating
 *       an unconfigured cache with no TTL.</li>
 *   <li>The cache manager is not transaction-aware and the writer takes no locks. Both features add
 *       Redis calls that run outside the {@link CacheErrorHandler}, and nothing may make a request
 *       depend on Redis being reachable. Eviction after commit is done explicitly instead, see
 *       {@code DashboardCacheInvalidator}.</li>
 *   <li>Writes and evictions are immediate. With Lettuce, Spring Data Redis 4 would otherwise send
 *       them asynchronously and forget about them: a failure would never reach the error handler
 *       (nothing logged), and an administrator's save could return before the stale dashboard
 *       entries are actually gone.</li>
 * </ul>
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, DashboardCacheProperties properties) {
        // A mapper of its own: the cache format must not change because someone customises the
        // mapper that renders HTTP responses.
        JsonMapper jsonMapper = JsonMapper.builder().build();
        Duration ttl = properties.ttl();
        RedisCacheWriter cacheWriter = RedisCacheWriter.create(connectionFactory,
                RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
        return RedisCacheManager.builder(cacheWriter)
                .withCacheConfiguration(CacheNames.POPULAR_ROLES,
                        singleEntryCache(ttl, jsonMapper, PopularRoleResponse.class))
                .withCacheConfiguration(CacheNames.TRENDING_ROLES,
                        singleEntryCache(ttl, jsonMapper, TrendingRoleResponse.class))
                .withCacheConfiguration(CacheNames.POPULAR_SKILLS,
                        singleEntryCache(ttl, jsonMapper, PopularSkillResponse.class))
                .disableCreateOnMissingCache()
                .build();
    }

    /** Without this, any Redis failure would propagate to the caller. */
    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

    /**
     * A cache whose one entry is a {@code List<elementType>} stored under the cache's own name
     * (no "cacheName::" prefix), so the Redis key is exactly the one the contract documents.
     */
    private static RedisCacheConfiguration singleEntryCache(Duration ttl, JsonMapper jsonMapper,
            Class<?> elementType) {
        JavaType listType = jsonMapper.getTypeFactory().constructCollectionType(List.class, elementType);
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableKeyPrefix()
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new JacksonJsonRedisSerializer<Object>(jsonMapper, listType)));
    }
}
