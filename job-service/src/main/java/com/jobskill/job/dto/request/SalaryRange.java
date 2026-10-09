package com.jobskill.job.dto.request;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Requires {@code salaryMax >= salaryMin} when a request carries both. The rule spans two fields, so
 * it is declared on the class; the violation is reported against {@code salaryMax} so the client can
 * show it next to that input.
 */
@Documented
@Constraint(validatedBy = SalaryRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface SalaryRange {

    String message() default "must be greater than or equal to salaryMin";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
