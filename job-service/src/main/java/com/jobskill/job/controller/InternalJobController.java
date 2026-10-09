package com.jobskill.job.controller;

import com.jobskill.job.dto.request.JobBatchRequest;
import com.jobskill.job.dto.response.JobSummaryResponse;
import com.jobskill.job.service.JobQueryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service endpoints under {@code /api/internal}, a prefix the public ingress does not
 * route. Callers still need a valid access token: interaction-service forwards the end user's.
 */
@RestController
@RequestMapping("/api/internal/jobs")
public class InternalJobController {

    private final JobQueryService jobQueryService;

    public InternalJobController(JobQueryService jobQueryService) {
        this.jobQueryService = jobQueryService;
    }

    /**
     * Lets interaction-service show a whole list of favourites or history entries with one call
     * instead of one call per job. A POST because the id list does not fit comfortably in a URL.
     */
    @PostMapping("/batch")
    public List<JobSummaryResponse> batch(@Valid @RequestBody JobBatchRequest request) {
        return jobQueryService.findByIds(request.ids());
    }
}
