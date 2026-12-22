package com.edudrive.pedagogy.domain.port;

public interface ConsentPort {
    boolean hasGpsConsent(Long lessonId);      // consentement GPS de l'élève pour cette leçon
}