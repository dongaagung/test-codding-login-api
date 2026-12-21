package com.example.loginapi.auth.exception;

/** Same message for unknown email and wrong password, so the response does not reveal which accounts exist. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password.");
    }
}
