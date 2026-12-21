package com.example.loginapi.auth.dto;

import com.example.loginapi.common.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank(message = "Email is required.")
        @Email(regexp = ValidationRules.EMAIL_PATTERN, message = "Email format is invalid.")
        @Size(max = ValidationRules.EMAIL_MAX_LENGTH, message = "Email must be at most 254 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(min = ValidationRules.PASSWORD_MIN_LENGTH, max = ValidationRules.PASSWORD_MAX_LENGTH,
                message = "Password must be between 8 and 64 characters.")
        @MaxUtf8Bytes(value = ValidationRules.PASSWORD_MAX_BYTES, message = "Password is too long.")
        String password) {

    public RegisterRequest {
        email = ValidationRules.trim(email);
    }

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", password=***]";
    }
}
