package com.tenpearls.contactmanagement.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tenpearls.contactmanagement.common.exception.ErrorCode;

import java.time.Instant;
import java.util.List;

/**
 * The single JSON shape for every API error.
 *
 * @param timestamp   when the error happened (UTC)
 * @param status      HTTP status code, e.g. 404
 * @param error       HTTP reason phrase, e.g. "Not Found"
 * @param code        machine-readable {@link ErrorCode}
 * @param message     human-readable message, safe to show to users
 * @param path        request path that failed
 * @param fieldErrors per-field problems; only present for validation errors
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        ErrorCode code,
        String message,
        String path,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldErrorDetail> fieldErrors) {

    public ErrorResponse {
        fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    public static ErrorResponse of(ErrorCode code, String message, String path) {
        return of(code, message, path, List.of());
    }

    public static ErrorResponse of(ErrorCode code, String message, String path, List<FieldErrorDetail> fieldErrors) {
        return new ErrorResponse(Instant.now(), code.getStatus().value(), code.getStatus().getReasonPhrase(),
                code, message, path, fieldErrors);
    }

    /** One invalid field (or parameter) and why it was rejected. */
    public record FieldErrorDetail(String field, String message) {
    }
}
