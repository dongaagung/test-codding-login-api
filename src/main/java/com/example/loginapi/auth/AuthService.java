package com.example.loginapi.auth;

import com.example.loginapi.auth.exception.AccountLockedException;
import com.example.loginapi.auth.exception.EmailAlreadyRegisteredException;
import com.example.loginapi.auth.exception.InvalidCredentialsException;
import com.example.loginapi.config.AuthProperties;
import com.example.loginapi.user.User;
import com.example.loginapi.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Password hashing runs outside any database transaction on purpose:
 * BCrypt is slow by design and must not hold a pooled connection while it works.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties.LoginProtection loginProtection;
    private final Clock clock;
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthProperties authProperties,
                       Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginProtection = authProperties.loginProtection();
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing-equalization");
    }

    public void register(String email, String rawPassword) {
        String normalizedEmail = normalize(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }

        User user = new User(normalizedEmail, passwordEncoder.encode(rawPassword), clock.instant());
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Another request registered the same email between the check above and this insert.
            throw new EmailAlreadyRegisteredException();
        }
    }

    public void login(String email, String rawPassword) {
        Optional<User> found = userRepository.findByEmail(normalize(email));
        if (found.isEmpty()) {
            // Spend the same BCrypt time as for a real account, so response time does not reveal which emails exist.
            passwordEncoder.matches(rawPassword, dummyPasswordHash);
            throw new InvalidCredentialsException();
        }

        User user = found.get();
        Instant now = clock.instant();
        if (user.isLockedAt(now)) {
            throw new AccountLockedException(user.getLockedUntil());
        }

        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            userRepository.recordFailedLogin(user.getId(),
                    loginProtection.maxFailedAttempts(),
                    now.plus(loginProtection.lockDuration()));
            throw new InvalidCredentialsException();
        }

        if (user.hasFailedLoginState()) {
            userRepository.resetFailedLogins(user.getId());
        }
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
