package com.tenpearls.contactmanagement.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Sign-up form. Email and phone are each optional, but at least one is required.
 * Values are normalized on construction, so validation checks what will be stored.
 */
public record RegisterRequest(
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 50) String lastName,
        @Email @Size(max = 254) String email,
        @Pattern(regexp = "\\+?\\d{7,15}", message = "must be 7 to 15 digits, optionally starting with +")
        String phone,
        // 72 is the most BCrypt can hash
        @NotNull @Size(min = 8, max = 72)
        @Pattern(regexp = "(?=.*[A-Za-z])(?=.*\\d).*", message = "must contain at least one letter and one digit")
        String password) {

    public RegisterRequest {
        firstName = firstName == null ? null : firstName.strip();
        lastName = lastName == null ? null : lastName.strip();
        email = trimToNull(email);
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
        }
        phone = trimToNull(phone);
    }

    @JsonIgnore
    @AssertTrue(message = "email or phone is required")
    public boolean isEmailOrPhoneProvided() {
        return email != null || phone != null;
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }
}
