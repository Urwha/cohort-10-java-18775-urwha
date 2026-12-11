package com.tenpearls.contactmanagement.common.exception;

/** 409: the request clashes with existing data, e.g. an email that is already registered. */
public class ConflictException extends AppException {

    public ConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
