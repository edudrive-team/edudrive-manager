package com.edudrive.packages.domain.model;

import java.util.UUID;

/** Forfait du catalogue (cahier §3.4.2) ; une modification ne touche pas les forfaits attribués. */
public record PackageOffer(
    UUID id,
    String name,
    String licenseCategory,
    int drivingMinutes,
    int mockExams,
    int validityDays,
    boolean active) {}
