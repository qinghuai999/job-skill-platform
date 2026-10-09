package com.jobskill.interaction.exception;

/**
 * A business-rule failure with a message that is safe to show to the caller.
 * Thrown by the service layer and translated to an {@link ApiError} by {@link GlobalExceptionHandler}.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
