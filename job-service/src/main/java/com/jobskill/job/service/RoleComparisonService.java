package com.jobskill.job.service;

import com.jobskill.job.dto.response.RoleComparisonResponse;
import com.jobskill.job.dto.response.RoleComparisonResponse.RoleMetrics;
import com.jobskill.job.dto.response.TopSkillResponse;
import com.jobskill.job.entity.JobRole;
import com.jobskill.job.exception.ApiException;
import com.jobskill.job.exception.ErrorCode;
import com.jobskill.job.mapper.AnalyticsMapper;
import com.jobskill.job.repository.AnalyticsRepository;
import com.jobskill.job.repository.JobRoleRepository;
import com.jobskill.job.repository.projection.RoleStatistics;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Side-by-side metrics of two roles, aggregated here so the frontend makes one call instead of
 * stitching several together. Not cached: the result depends on which pair is asked for.
 */
@Service
public class RoleComparisonService {

    /** The comparison is defined for a pair; this is not a general "compare N roles" endpoint. */
    private static final int ROLES_PER_COMPARISON = 2;
    private static final int TOP_SKILLS = 3;
    private static final int SALARY_SCALE = 2;

    private final JobRoleRepository jobRoleRepository;
    private final AnalyticsRepository analyticsRepository;
    private final Clock clock;

    public RoleComparisonService(JobRoleRepository jobRoleRepository, AnalyticsRepository analyticsRepository,
            Clock clock) {
        this.jobRoleRepository = jobRoleRepository;
        this.analyticsRepository = analyticsRepository;
        this.clock = clock;
    }

    /**
     * Four statements regardless of data volume: the two roles, their statistics, and one top-skills
     * query per role. One read-only transaction, so all figures come from the same snapshot.
     */
    @Transactional(readOnly = true)
    public RoleComparisonResponse compare(List<Long> roleIds) {
        requireTwoDistinctIds(roleIds);
        Map<Long, JobRole> roles = jobRoleRepository.findAllById(roleIds).stream()
                .collect(Collectors.toMap(JobRole::getId, Function.identity()));
        for (Long roleId : roleIds) {
            if (!roles.containsKey(roleId)) {
                throw new ApiException(ErrorCode.ROLE_NOT_FOUND, "Job role " + roleId + " does not exist");
            }
        }

        AnalyticsPeriods periods = AnalyticsPeriods.endingOn(LocalDate.now(clock));
        Map<Long, RoleStatistics> statistics = analyticsRepository
                .findRoleStatistics(roleIds, periods.previousStart(), periods.previousEnd(),
                        periods.currentStart(), periods.currentEnd())
                .stream()
                .collect(Collectors.toMap(RoleStatistics::roleId, Function.identity()));

        List<RoleMetrics> metrics = new ArrayList<>();
        for (Long roleId : roleIds) {
            List<TopSkillResponse> topSkills = analyticsRepository
                    .findMostRequiredSkillsOfRole(roleId, Limit.of(TOP_SKILLS)).stream()
                    .map(AnalyticsMapper::toTopSkill)
                    .toList();
            metrics.add(toMetrics(roles.get(roleId), statistics.get(roleId), topSkills));
        }
        return new RoleComparisonResponse(metrics);
    }

    private static void requireTwoDistinctIds(List<Long> roleIds) {
        boolean valid = roleIds.size() == ROLES_PER_COMPARISON
                && roleIds.stream().noneMatch(Objects::isNull)
                && !roleIds.get(0).equals(roleIds.get(1));
        if (!valid) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "ids must contain exactly two different role ids");
        }
    }

    /** @param statistics {@code null} when the role has no postings at all */
    private static RoleMetrics toMetrics(JobRole role, RoleStatistics statistics, List<TopSkillResponse> topSkills) {
        long jobCount = statistics == null ? 0 : statistics.jobCount();
        long currentCount = statistics == null ? 0 : statistics.currentCount();
        long previousCount = statistics == null ? 0 : statistics.previousCount();
        Double averageSalary = statistics == null ? null : statistics.averageSalary();
        Growth growth = Growth.between(currentCount, previousCount);
        return new RoleMetrics(
                role.getId(),
                role.getName(),
                jobCount,
                // valueOf goes through the double's shortest decimal form, so the rounding is applied
                // to the figure MySQL computed and not to binary floating-point noise.
                averageSalary == null ? null : BigDecimal.valueOf(averageSalary).setScale(SALARY_SCALE,
                        RoundingMode.HALF_UP),
                currentCount,
                previousCount,
                growth.rate(),
                growth.isNew(),
                topSkills);
    }
}
