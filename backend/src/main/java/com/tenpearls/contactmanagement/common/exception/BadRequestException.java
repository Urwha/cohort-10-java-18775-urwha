package com.tenpearls.contactmanagement.common.exception;

/** 400: the request is well-formed but breaks a business rule, e.g. a wrong old password. */
public class BadRequestException extends AppException {

    public BadRequestException(String message) {
        super(ErrorCode.BAD_REQUEST, message);
    }
}
