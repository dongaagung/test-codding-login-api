package com.example.loginapi.auth.exception;

import java.time.Instant;

public class AccountLockedException extends RuntimeException {

    private final transient Instant lockedUntil;

    public AccountLockedException(Instant lockedUntil) {
        super("Too many failed login attempts. Try again later.");
        this.lockedUntil = lockedUntil;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
