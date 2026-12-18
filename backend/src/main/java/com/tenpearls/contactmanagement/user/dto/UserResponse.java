package com.tenpearls.contactmanagement.user.dto;

import com.tenpearls.contactmanagement.user.entity.User;

/** Public view of a user. Never includes the password hash. */
public record UserResponse(Long id, String firstName, String lastName, String email, String phone) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getPhone());
    }
}
