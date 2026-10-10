package com.jobskill.job.dto.request;

import com.jobskill.job.entity.EmploymentType;
import java.math.BigDecimal;

/**
 * The optional filters of {@code GET /api/jobs}. A {@code null} or blank value means "no filter".
 *
 * @param keyword   start of a word in the title or the company name, or whole words of a skill name
 * @param location  substring of the location
 * @param skill     exact skill name
 * @param minSalary lower limit for the advertised minimum salary
 */
public record JobSearchCriteria(
        String keyword,
        String location,
        String skill,
        BigDecimal minSalary,
        EmploymentType employmentType) {
}
