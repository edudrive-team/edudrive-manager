package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

public interface ConsentPort {
    boolean hasGpsConsent(UUID lessonId);      // consentement GPS de l'élève pour cette leçon
}