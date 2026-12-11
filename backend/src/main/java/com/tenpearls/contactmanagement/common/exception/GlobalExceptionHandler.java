package com.tenpearls.contactmanagement.common.exception;

import com.tenpearls.contactmanagement.common.response.ErrorResponse;
import com.tenpearls.contactmanagement.common.response.ErrorResponse.FieldErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns every exception thrown by a controller into an {@link ErrorResponse}.
 *
 * <p>Client errors (4xx) are logged at WARN in one line. Server errors (5xx) are logged at ERROR
 * with the stack trace, and the client only gets a generic message so internals never leak.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    static final String GENERIC_SERVER_ERROR = "An unexpected error occurred. Please try again later.";

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorResponse> handleAppException(AppException ex, HttpServletRequest request) {
        return clientError(ex.getErrorCode(), ex.getMessage(), request);
    }

    /** {@code @Valid} request body failed bean validation. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleInvalidBody(MethodArgumentNotValidException ex,
                                                           HttpServletRequest request) {
        List<FieldErrorDetail> fieldErrors = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.add(new FieldErrorDetail(error.getField(), error.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors().forEach(error ->
                fieldErrors.add(new FieldErrorDetail(error.getObjectName(), error.getDefaultMessage())));
        return validationError(fieldErrors, request);
    }

    /** Constraint on a controller method parameter failed, e.g. {@code @Min(1)} on a path variable. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameters(HandlerMethodValidationException ex,
                                                                 HttpServletRequest request) {
        List<FieldErrorDetail> fieldErrors = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            String parameter = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error ->
                    fieldErrors.add(new FieldErrorDetail(parameter, error.getDefaultMessage())));
        });
        return validationError(fieldErrors, request);
    }

    /** Constraint failed in a {@code @Validated} service or component method. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex,
                                                                   HttpServletRequest request) {
        List<FieldErrorDetail> fieldErrors = ex.getConstraintViolations().stream()
                .map(violation -> new FieldErrorDetail(lastNode(violation.getPropertyPath().toString()),
                        violation.getMessage()))
                .toList();
        return validationError(fieldErrors, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        return clientError(ErrorCode.MALFORMED_REQUEST, "Request body is missing or is not valid JSON", request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                            HttpServletRequest request) {
        String message = "Parameter '" + ex.getName() + "' has an invalid value: '" + ex.getValue() + "'";
        return clientError(ErrorCode.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex,
                                                                HttpServletRequest request) {
        String message = "Required parameter '" + ex.getParameterName() + "' is missing";
        return clientError(ErrorCode.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                  HttpServletRequest request) {
        String message = "HTTP method " + ex.getMethod() + " is not supported for this endpoint";
        return clientError(ErrorCode.METHOD_NOT_ALLOWED, message, request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
                                                                     HttpServletRequest request) {
        return clientError(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Content type is not supported; use application/json",
                request);
    }

    /** No controller or static resource matches the URL. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoEndpoint(NoResourceFoundException ex, HttpServletRequest request) {
        return clientError(ErrorCode.NOT_FOUND, "No endpoint found for this path", request);
    }

    /** Database rejected the write (unique index, foreign key, check constraint). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex,
                                                             HttpServletRequest request) {
        log.warn("{} {} -> data integrity violation: {}", request.getMethod(), request.getRequestURI(),
                ex.getMostSpecificCause().getMessage());
        return build(ErrorCode.CONFLICT, "The request conflicts with existing data", request);
    }

    /** Anything not handled above is a bug: log it fully, tell the client as little as possible. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("{} {} -> unhandled exception", request.getMethod(), request.getRequestURI(), ex);
        return build(ErrorCode.INTERNAL_ERROR, GENERIC_SERVER_ERROR, request);
    }

    private ResponseEntity<ErrorResponse> validationError(List<FieldErrorDetail> fieldErrors,
                                                          HttpServletRequest request) {
        log.warn("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(), ErrorCode.VALIDATION_FAILED,
                fieldErrors);
        ErrorResponse body = ErrorResponse.of(ErrorCode.VALIDATION_FAILED, "Request validation failed",
                request.getRequestURI(), fieldErrors);
        return ResponseEntity.status(body.status()).body(body);
    }

    private ResponseEntity<ErrorResponse> clientError(ErrorCode code, String message, HttpServletRequest request) {
        log.warn("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(), code, message);
        return build(code, message, request);
    }

    private static ResponseEntity<ErrorResponse> build(ErrorCode code, String message, HttpServletRequest request) {
        ErrorResponse body = ErrorResponse.of(code, message, request.getRequestURI());
        return ResponseEntity.status(body.status()).body(body);
    }

    /** "register.request.email" -> "email" */
    private static String lastNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        return dot < 0 ? propertyPath : propertyPath.substring(dot + 1);
    }
}
