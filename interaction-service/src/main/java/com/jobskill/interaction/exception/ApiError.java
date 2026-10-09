package com.jobskill.interaction.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * The single error response format used by every endpoint of every service.
 *
 * @param error       machine-readable code, e.g. {@code JOB_NOT_FOUND}
 * @param message     human-readable explanation; never contains internal details
 * @param fieldErrors per-field problems, present only for request validation failures
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
