package com.tenpearls.contactmanagement.common.exception;

import java.util.Objects;

/**
 * Base class for errors the application raises on purpose. Its message is safe to show to clients;
 * {@link GlobalExceptionHandler} turns it into an {@code ErrorResponse} with the code's HTTP status.
 */
public abstract class AppException extends RuntimeException {

    private final ErrorCode errorCode;

    protected AppException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
