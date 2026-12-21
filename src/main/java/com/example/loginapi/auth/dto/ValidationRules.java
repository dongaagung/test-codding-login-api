package com.example.loginapi.auth.dto;

final class ValidationRules {

    /** One "@", no whitespace, and a dot in the domain. Stricter than the default {@code @Email}, which accepts "a@b". */
    static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    static final int EMAIL_MAX_LENGTH = 254;

    /** Length rules follow NIST SP 800-63B: a minimum length and no composition rules. */
    static final int PASSWORD_MIN_LENGTH = 8;
    static final int PASSWORD_MAX_LENGTH = 64;
    static final int PASSWORD_MAX_BYTES = 72;

    private ValidationRules() {
    }

    /** Emails are trimmed before validation. Passwords are never trimmed: spaces are valid password characters. */
    static String trim(String email) {
        return email == null ? null : email.strip();
    }
}
