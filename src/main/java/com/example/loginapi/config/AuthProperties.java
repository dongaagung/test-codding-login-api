package com.example.loginapi.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(@Valid @NotNull Password password, @Valid @NotNull LoginProtection loginProtection) {

    public record Password(@Min(4) @Max(31) int bcryptStrength) {
    }

    public record LoginProtection(@Min(1) int maxFailedAttempts, @NotNull Duration lockDuration) {
    }
}
