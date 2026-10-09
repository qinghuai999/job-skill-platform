package com.jobskill.interaction.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Translates every failure into an {@link ApiError}.
 *
 * <p>Extending {@link ResponseEntityExceptionHandler} routes Spring MVC's own exceptions
 * (malformed JSON, missing parameter, unknown path, unsupported method) through
 * {@link #handleExceptionInternal}, so they use the same format as business errors.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException ex, HttpServletRequest request) {
        ErrorCode code = ex.getErrorCode();
        return respond(code.status(), code.name(), ex.getMessage(), request.getRequestURI(), null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        // The reason (missing, malformed or expired token) is logged but not returned,
        // so a caller probing the API learns nothing about why a token was rejected.
        log.debug("Rejected unauthenticated request to {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorCode code = ErrorCode.UNAUTHENTICATED;
        return respond(code.status(), code.name(), "A valid access token is required", request.getRequestURI(), null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        ErrorCode code = ErrorCode.FORBIDDEN;
        return respond(code.status(), code.name(), "You do not have permission to perform this action",
                request.getRequestURI(), null);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex,
            HttpServletRequest request) {
        List<ApiError.FieldError> fieldErrors = ex.getConstraintViolations().stream()
                .map(violation -> new ApiError.FieldError(violation.getPropertyPath().toString(),
                        violation.getMessage()))
                .toList();
        ErrorCode code = ErrorCode.VALIDATION_ERROR;
        return respond(code.status(), code.name(), "Request validation failed", request.getRequestURI(), fieldErrors);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception while processing {} {}", request.getMethod(), request.getRequestURI(), ex);
        ErrorCode code = ErrorCode.INTERNAL_ERROR;
        return respond(code.status(), code.name(), "An unexpected error occurred", request.getRequestURI(), null);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiError.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiError.FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        return validationFailure(fieldErrors, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiError.FieldError> fieldErrors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new ApiError.FieldError(
                                result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
                .toList();
        return validationFailure(fieldErrors, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        if (status.is5xxServerError()) {
            log.error("Request to {} failed", path(request), ex);
            ErrorCode code = ErrorCode.INTERNAL_ERROR;
            return widen(respond(status, code.name(), "An unexpected error occurred", path(request), null));
        }
        // Every other 4xx raised by the framework keeps its HTTP reason as the code, e.g. METHOD_NOT_ALLOWED.
        String code = status == HttpStatus.BAD_REQUEST ? ErrorCode.VALIDATION_ERROR.name() : status.name();
        String message = ex instanceof org.springframework.web.ErrorResponse errorResponse
                && errorResponse.getBody().getDetail() != null
                        ? errorResponse.getBody().getDetail()
                        : status.getReasonPhrase();
        return widen(respond(status, code, message, path(request), null));
    }

    private ResponseEntity<Object> validationFailure(List<ApiError.FieldError> fieldErrors, WebRequest request) {
        ErrorCode code = ErrorCode.VALIDATION_ERROR;
        return widen(respond(code.status(), code.name(), "Request validation failed", path(request), fieldErrors));
    }

    private static ResponseEntity<ApiError> respond(HttpStatus status, String code, String message, String path,
            List<ApiError.FieldError> fieldErrors) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), code, message, path, fieldErrors));
    }

    private static String path(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }

    @SuppressWarnings("unchecked")
    private static ResponseEntity<Object> widen(ResponseEntity<ApiError> response) {
        return (ResponseEntity<Object>) (ResponseEntity<?>) response;
    }
}
