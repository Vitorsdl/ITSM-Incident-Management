package com.itsm.config;

import com.itsm.incident.application.IncidentForbiddenException;
import com.itsm.incident.application.IncidentConflictException;
import com.itsm.incident.application.IncidentNotFoundException;
import com.itsm.incident.application.IncidentValidationException;
import com.itsm.incident.domain.InvalidIncidentRequestException;
import com.itsm.incident.domain.InvalidIncidentTransitionException;

import java.time.Instant;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
    public ResponseEntity<ApiError> handleAuthentication(Exception exception, HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, "Invalid username or password", request);
    }

    @ExceptionHandler(IncidentForbiddenException.class)
    public ResponseEntity<ApiError> handleForbidden(
        IncidentForbiddenException exception,
        HttpServletRequest request
    ) {
        return error(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(IncidentNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(
        IncidentNotFoundException exception,
        HttpServletRequest request
    ) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler({
        IncidentValidationException.class,
        InvalidIncidentRequestException.class,
        MethodArgumentNotValidException.class,
        BindException.class,
        HandlerMethodValidationException.class,
        ConstraintViolationException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        HttpMessageNotReadableException.class
    })
    public ResponseEntity<ApiError> handleBadRequest(Exception exception, HttpServletRequest request) {
        String message = switch (exception) {
            case MethodArgumentNotValidException validationException ->
                validationMessage(validationException.getBindingResult().getFieldErrors());
            case BindException bindException ->
                validationMessage(bindException.getBindingResult().getFieldErrors());
            case HttpMessageNotReadableException ignored -> "Malformed or invalid request body";
            case MethodArgumentTypeMismatchException mismatchException ->
                "Invalid value for parameter: " + mismatchException.getName();
            case MissingServletRequestParameterException missingParameterException ->
                "Missing required parameter: " + missingParameterException.getParameterName();
            default -> exception.getMessage();
        };
        return error(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleUnsupportedMediaType(
        HttpMediaTypeNotSupportedException exception,
        HttpServletRequest request
    ) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported request content type", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotAllowed(
        HttpRequestMethodNotSupportedException exception,
        HttpServletRequest request
    ) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method is not supported for this resource", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResourceFound(
        NoResourceFoundException exception,
        HttpServletRequest request
    ) {
        return error(HttpStatus.NOT_FOUND, "Resource not found", request);
    }

    @ExceptionHandler({
        InvalidIncidentTransitionException.class,
        IncidentConflictException.class,
        DataIntegrityViolationException.class,
        OptimisticLockingFailureException.class
    })
    public ResponseEntity<ApiError> handleConflict(Exception exception, HttpServletRequest request) {
        String message = switch (exception) {
            case OptimisticLockingFailureException ignored ->
                "The incident was changed by another operation; reload it and retry";
            case DataIntegrityViolationException ignored ->
                "The request conflicts with existing data";
            default -> exception.getMessage();
        };
        return error(HttpStatus.CONFLICT, message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        LOGGER.error("Unhandled API exception of type {}", exception.getClass().getName());
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request);
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<ApiError> handleMissingAuthentication(
        AuthenticationCredentialsNotFoundException exception,
        HttpServletRequest request
    ) {
        return error(HttpStatus.UNAUTHORIZED, "Authentication is required", request);
    }

    private String validationMessage(List<FieldError> fieldErrors) {
        FieldError firstError = fieldErrors.stream().findFirst().orElse(null);
        return firstError == null ? "Request validation failed" : firstError.getField() + ": " + firstError.getDefaultMessage();
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, HttpServletRequest request) {
        ApiError body = new ApiError(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            message == null || message.isBlank() ? status.getReasonPhrase() : message,
            request.getRequestURI()
        );
        return ResponseEntity.status(status).body(body);
    }

    public record ApiError(Instant timestamp, int status, String error, String message, String path) {
    }
}
