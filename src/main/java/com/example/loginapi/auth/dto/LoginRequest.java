package com.example.loginapi.auth.dto;

import com.example.loginapi.common.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login checks only the shape of the input, not the password policy:
 * a policy change must not lock out users whose passwords were valid when they registered.
 */
public record LoginRequest(

        @NotBlank(message = "Email is required.")
        @Email(regexp = ValidationRules.EMAIL_PATTERN, message = "Email format is invalid.")
        @Size(max = ValidationRules.EMAIL_MAX_LENGTH, message = "Email must be at most 254 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @MaxUtf8Bytes(value = ValidationRules.PASSWORD_MAX_BYTES, message = "Password is too long.")
        String password) {

    public LoginRequest {
        email = ValidationRules.trim(email);
    }

    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=***]";
    }
}
