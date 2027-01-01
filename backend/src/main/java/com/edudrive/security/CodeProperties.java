package com.edudrive.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Codes à usage unique, réglables sous edudrive.security.code. Le délai entre deux envois et le
 * plafond quotidien limitent le spam et les essais cumulés sur des codes successifs.
 */
@Validated
@ConfigurationProperties("edudrive.security.code")
public record CodeProperties(
    @DefaultValue("15m") @NotNull Duration ttl,
    @DefaultValue("7d") @NotNull Duration invitationTtl,
    @DefaultValue("5") @Min(1) int maxAttempts,
    @DefaultValue("60s") @NotNull Duration resendDelay,
    @DefaultValue("10") @Min(1) int maxPerDay) {}
