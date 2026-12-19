package com.edudrive.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Verrouillage temporaire ; modifiable par edudrive.security.login.max-attempts et lock-duration. */
@Validated
@ConfigurationProperties("edudrive.security.login")
public record LoginProperties(
    @DefaultValue("5") @Min(1) int maxAttempts,
    @DefaultValue("15m") @NotNull Duration lockDuration) {}
