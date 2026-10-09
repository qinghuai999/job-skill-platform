package com.jobskill.job.dto.response;

/** @param industry {@code null} when unknown */
public record CompanyResponse(Long id, String name, String industry) {
}
