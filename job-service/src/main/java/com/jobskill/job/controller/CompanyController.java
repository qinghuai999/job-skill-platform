package com.jobskill.job.controller;

import com.jobskill.job.dto.response.CompanyResponse;
import com.jobskill.job.service.ReferenceDataService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/companies")
public class CompanyController {

    private final ReferenceDataService referenceDataService;

    public CompanyController(ReferenceDataService referenceDataService) {
        this.referenceDataService = referenceDataService;
    }

    @GetMapping
    public List<CompanyResponse> list() {
        return referenceDataService.listCompanies();
    }
}
