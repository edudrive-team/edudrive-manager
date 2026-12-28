// ConsentAdapter.java
package com.edudrive.pedagogy.infrastructure.persistence;

import com.edudrive.pedagogy.domain.port.ConsentPort;
import com.edudrive.pedagogy.infrastructure.persistence.repository.GpsConsentJpaRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ConsentAdapter implements ConsentPort {
    private final GpsConsentJpaRepository repo;
    public ConsentAdapter(GpsConsentJpaRepository repo) { this.repo = repo; }
    public boolean hasGpsConsent(UUID lessonId) {
        return repo.findById(lessonId).map(c -> c.granted).orElse(false);
    }
}