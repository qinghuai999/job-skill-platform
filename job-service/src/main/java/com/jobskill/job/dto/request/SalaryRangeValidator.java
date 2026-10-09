package com.jobskill.job.dto.request;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class SalaryRangeValidator implements ConstraintValidator<SalaryRange, JobPostingRequest> {

    @Override
    public boolean isValid(JobPostingRequest request, ConstraintValidatorContext context) {
        if (request == null || request.salaryMin() == null || request.salaryMax() == null
                || request.salaryMax().compareTo(request.salaryMin()) >= 0) {
            return true;
        }
        // Re-attach the violation to a field: a class-level violation has no field name and would
        // be missing from the fieldErrors list of the error response.
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("salaryMax")
                .addConstraintViolation();
        return false;
    }
}
