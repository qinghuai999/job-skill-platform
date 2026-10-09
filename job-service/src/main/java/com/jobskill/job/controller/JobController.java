package com.jobskill.job.controller;

import com.jobskill.job.dto.request.JobPostingRequest;
import com.jobskill.job.dto.request.JobSearchCriteria;
import com.jobskill.job.dto.response.JobDetailResponse;
import com.jobskill.job.dto.response.JobSummaryResponse;
import com.jobskill.job.dto.response.PageResponse;
import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.service.JobCommandService;
import com.jobskill.job.service.JobQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private static final String DEFAULT_PAGE_SIZE = "20";
    private static final int MAX_PAGE_SIZE = 100;
    /**
     * The row offset of a page (page x size) is an {@code int} in the SQL LIMIT clause. Page numbers
     * beyond this bound could only ever be empty, so they are rejected instead of overflowing.
     */
    private static final int MAX_PAGE_INDEX = Integer.MAX_VALUE / MAX_PAGE_SIZE - 1;
    private static final String DEFAULT_RECENT_LIMIT = "10";
    private static final int MAX_RECENT_LIMIT = 50;

    private final JobQueryService jobQueryService;
    private final JobCommandService jobCommandService;

    public JobController(JobQueryService jobQueryService, JobCommandService jobCommandService) {
        this.jobQueryService = jobQueryService;
        this.jobCommandService = jobCommandService;
    }

    /**
     * A parameter that is absent or empty is not a filter. An {@code employmentType} that is not one
     * of the enum names fails conversion and is answered with 400 by the global handler.
     */
    @GetMapping
    public PageResponse<JobSummaryResponse> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) BigDecimal minSalary,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE_INDEX) int page,
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        JobSearchCriteria criteria = new JobSearchCriteria(keyword, location, skill, minSalary, employmentType);
        return jobQueryService.search(criteria, page, size);
    }

    /**
     * Declared next to {@code /{id}} on purpose: Spring MVC prefers a literal path segment to a
     * path variable, so {@code /api/jobs/recent} always lands here and "recent" is never read as an id.
     */
    @GetMapping("/recent")
    public List<JobSummaryResponse> recent(
            @RequestParam(defaultValue = DEFAULT_RECENT_LIMIT) @Min(1) @Max(MAX_RECENT_LIMIT) int limit) {
        return jobQueryService.findRecent(limit);
    }

    @GetMapping("/{id}")
    public JobDetailResponse getById(@PathVariable long id) {
        return jobQueryService.getById(id);
    }

    /** ADMIN only; enforced in {@code SecurityConfig}. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobDetailResponse create(@Valid @RequestBody JobPostingRequest request) {
        return jobCommandService.create(request);
    }

    /** ADMIN only; enforced in {@code SecurityConfig}. */
    @PutMapping("/{id}")
    public JobDetailResponse update(@PathVariable long id, @Valid @RequestBody JobPostingRequest request) {
        return jobCommandService.update(id, request);
    }
}
