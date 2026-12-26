// SignatureAdapter.java
package com.edudrive.pedagogy.infrastructure.persistence;

import com.edudrive.pedagogy.domain.port.SignaturePort;
import com.edudrive.pedagogy.infrastructure.persistence.entity.SignatureEntity;
import com.edudrive.pedagogy.infrastructure.persistence.repository.SignatureJpaRepository;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class SignatureAdapter implements SignaturePort {
    private final SignatureJpaRepository repo;
    private final Clock clock;
    public SignatureAdapter(SignatureJpaRepository repo, Clock clock) { this.repo = repo; this.clock = clock; }

    public void save(Long assessmentId, byte[] png) {
        SignatureEntity e = new SignatureEntity();
        e.assessmentId = assessmentId;
        e.png = png;
        e.signedAt = clock.instant();
        repo.save(e);
    }

    public Optional<byte[]> find(Long assessmentId) {
        return repo.findById(assessmentId).map(e -> e.png);
    }
}