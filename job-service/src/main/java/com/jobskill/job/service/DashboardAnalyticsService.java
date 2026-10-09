package com.jobskill.job.service;

import com.jobskill.job.config.CacheNames;
import com.jobskill.job.dto.response.PopularRoleResponse;
import com.jobskill.job.dto.response.PopularSkillResponse;
import com.jobskill.job.dto.response.TrendingRoleResponse;
import com.jobskill.job.mapper.AnalyticsMapper;
import com.jobskill.job.repository.AnalyticsRepository;
import com.jobskill.job.repository.projection.RolePeriodCounts;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * The three dashboard rankings. Each is computed by one aggregate query and cached in Redis under
 * the key in {@link CacheNames}; {@link DashboardCacheInvalidator} evicts them when postings change.
 *
 * <p>The methods are intentionally not {@code @Transactional}: each runs a single query (the
 * repository supplies the read-only transaction), and without a transaction around the cache lookup
 * a cache hit never takes a database connection.
 */
@Service
public class DashboardAnalyticsService {

    /** Every dashboard widget shows at most this many rows. */
    private static final int RANKING_SIZE = 10;

    /** New roles are ranked among themselves by how many postings they have. */
    private static final Comparator<TrendingRoleResponse> NEW_ROLES_ORDER = Comparator
            .comparing(TrendingRoleResponse::currentCount, Comparator.reverseOrder())
            .thenComparing(TrendingRoleResponse::roleName);

    /** Fastest growing first; equal rates are ordered by current volume, then by name, to be stable. */
    private static final Comparator<TrendingRoleResponse> ESTABLISHED_ROLES_ORDER = Comparator
            .comparing(TrendingRoleResponse::growthRate, Comparator.reverseOrder())
            .thenComparing(TrendingRoleResponse::currentCount, Comparator.reverseOrder())
            .thenComparing(TrendingRoleResponse::roleName);

    private final AnalyticsRepository analyticsRepository;
    private final Clock clock;

    public DashboardAnalyticsService(AnalyticsRepository analyticsRepository, Clock clock) {
        this.analyticsRepository = analyticsRepository;
        this.clock = clock;
    }

    /** Popular = most postings over all data, regardless of date. */
    @Cacheable(cacheNames = CacheNames.POPULAR_ROLES, key = CacheNames.KEY_IS_CACHE_NAME)
    public List<PopularRoleResponse> popularRoles() {
        return analyticsRepository.findRolesByPostingCount(Limit.of(RANKING_SIZE)).stream()
                .map(AnalyticsMapper::toPopularRole)
                .toList();
    }

    /** Popular = required by the most postings over all data. */
    @Cacheable(cacheNames = CacheNames.POPULAR_SKILLS, key = CacheNames.KEY_IS_CACHE_NAME)
    public List<PopularSkillResponse> popularSkills() {
        return analyticsRepository.findSkillsByPostingCount(Limit.of(RANKING_SIZE)).stream()
                .map(AnalyticsMapper::toPopularSkill)
                .toList();
    }

    /**
     * Trending = growing fastest from the previous 30 days to the current 30 days (see
     * {@link AnalyticsPeriods} and {@link Growth}), which is different from having the most postings.
     *
     * <p>Order: roles that are new in the current period first, then the others by growth rate.
     * A role with postings in neither period does not appear. The ranking is done here rather than
     * in SQL because it depends on the derived rate; its input is one row per role, never postings.
     */
    @Cacheable(cacheNames = CacheNames.TRENDING_ROLES, key = CacheNames.KEY_IS_CACHE_NAME)
    public List<TrendingRoleResponse> trendingRoles() {
        AnalyticsPeriods periods = AnalyticsPeriods.endingOn(LocalDate.now(clock));
        List<TrendingRoleResponse> roles = analyticsRepository
                .countPostingsPerRoleInPeriods(periods.previousStart(), periods.currentStart(), periods.currentEnd())
                .stream()
                .map(DashboardAnalyticsService::toTrendingRole)
                .toList();
        return Stream.concat(
                        roles.stream().filter(TrendingRoleResponse::isNew).sorted(NEW_ROLES_ORDER),
                        roles.stream().filter(role -> !role.isNew()).sorted(ESTABLISHED_ROLES_ORDER))
                .limit(RANKING_SIZE)
                .toList();
    }

    private static TrendingRoleResponse toTrendingRole(RolePeriodCounts counts) {
        Growth growth = Growth.between(counts.currentCount(), counts.previousCount());
        return new TrendingRoleResponse(counts.roleId(), counts.roleName(), counts.currentCount(),
                counts.previousCount(), growth.rate(), growth.isNew());
    }
}
