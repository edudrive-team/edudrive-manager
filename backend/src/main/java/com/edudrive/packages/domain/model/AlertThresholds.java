package com.edudrive.packages.domain.model;

/** Seuils des alertes : solde faible en minutes, expiration proche en jours. */
public record AlertThresholds(int lowBalanceMinutes, int expiringWithinDays) {}
