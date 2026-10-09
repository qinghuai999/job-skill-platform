package com.jobskill.job.controller;

import com.jobskill.job.dto.response.PopularSkillResponse;
import com.jobskill.job.dto.response.SkillResponse;
import com.jobskill.job.service.DashboardAnalyticsService;
import com.jobskill.job.service.ReferenceDataService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/skills")
public class SkillController {

    private final ReferenceDataService referenceDataService;
    private final DashboardAnalyticsService dashboardAnalyticsService;

    public SkillController(ReferenceDataService referenceDataService,
            DashboardAnalyticsService dashboardAnalyticsService) {
        this.referenceDataService = referenceDataService;
        this.dashboardAnalyticsService = dashboardAnalyticsService;
    }

    @GetMapping
    public List<SkillResponse> list() {
        return referenceDataService.listSkills();
    }

    @GetMapping("/popular")
    public List<PopularSkillResponse> popular() {
        return dashboardAnalyticsService.popularSkills();
    }
}
