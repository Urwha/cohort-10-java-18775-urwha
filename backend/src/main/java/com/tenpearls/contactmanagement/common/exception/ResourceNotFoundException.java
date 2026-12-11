package com.tenpearls.contactmanagement.common.exception;

/** 404: the requested resource doesn't exist, or doesn't belong to the current user. */
public class ResourceNotFoundException extends AppException {

    public ResourceNotFoundException(String message) {
        super(ErrorCode.NOT_FOUND, message);
    }

    /** e.g. {@code new ResourceNotFoundException("Contact", 42)} gives "Contact with id 42 not found". */
    public ResourceNotFoundException(String resourceName, Object id) {
        this(resourceName + " with id " + id + " not found");
    }
}
