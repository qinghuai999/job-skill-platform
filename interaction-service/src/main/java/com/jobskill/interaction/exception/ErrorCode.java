package com.jobskill.interaction.exception;

import org.springframework.http.HttpStatus;

/**
 * Machine-readable error identifiers returned in the {@code error} field of {@link ApiError}.
 * Clients branch on these names, so renaming one is a breaking API change.
 */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND),
    FAVOURITE_ALREADY_EXISTS(HttpStatus.CONFLICT),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),
    JOB_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
