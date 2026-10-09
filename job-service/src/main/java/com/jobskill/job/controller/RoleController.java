package com.jobskill.job.controller;

import com.jobskill.job.dto.response.PopularRoleResponse;
import com.jobskill.job.dto.response.RoleComparisonResponse;
import com.jobskill.job.dto.response.RoleResponse;
import com.jobskill.job.dto.response.TrendingRoleResponse;
import com.jobskill.job.service.DashboardAnalyticsService;
import com.jobskill.job.service.ReferenceDataService;
import com.jobskill.job.service.RoleComparisonService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final ReferenceDataService referenceDataService;
    private final DashboardAnalyticsService dashboardAnalyticsService;
    private final RoleComparisonService roleComparisonService;

    public RoleController(ReferenceDataService referenceDataService,
            DashboardAnalyticsService dashboardAnalyticsService, RoleComparisonService roleComparisonService) {
        this.referenceDataService = referenceDataService;
        this.dashboardAnalyticsService = dashboardAnalyticsService;
        this.roleComparisonService = roleComparisonService;
    }

    @GetMapping
    public List<RoleResponse> list() {
        return referenceDataService.listRoles();
    }

    @GetMapping("/popular")
    public List<PopularRoleResponse> popular() {
        return dashboardAnalyticsService.popularRoles();
    }

    @GetMapping("/trending")
    public List<TrendingRoleResponse> trending() {
        return dashboardAnalyticsService.trendingRoles();
    }

    /** {@code ids} is a comma-separated pair such as {@code ids=3,7}; the response keeps that order. */
    @GetMapping("/compare")
    public RoleComparisonResponse compare(@RequestParam List<Long> ids) {
        return roleComparisonService.compare(ids);
    }
}
