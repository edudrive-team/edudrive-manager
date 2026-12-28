// QrTokenAdapter.java : jeton aléatoire de 5 minutes, stocké haché
package com.edudrive.pedagogy.infrastructure.persistence;

import com.edudrive.pedagogy.domain.port.QrTokenPort;
import com.edudrive.pedagogy.infrastructure.persistence.entity.QrTokenEntity;
import com.edudrive.pedagogy.infrastructure.persistence.repository.QrTokenJpaRepository;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class QrTokenAdapter implements QrTokenPort {
    private final QrTokenJpaRepository repo;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public QrTokenAdapter(QrTokenJpaRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    public String create(UUID lessonId, UUID studentId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        QrTokenEntity e = new QrTokenEntity();
        e.tokenHash = hash(token);
        e.lessonId = lessonId;
        e.studentId = studentId;
        e.createdAt = clock.instant();
        e.expiresAt = e.createdAt.plus(Duration.ofMinutes(5));
        repo.save(e);
        return token;
    }

    public boolean isValid(String token, UUID lessonId, UUID studentId, Instant at) {
        if (token == null) return false;
        return repo.findById(hash(token))
                .filter(e -> e.lessonId.equals(lessonId) && e.studentId.equals(studentId))
                .filter(e -> !at.isBefore(e.createdAt.minusSeconds(60)) && !at.isAfter(e.expiresAt))
                .isPresent();
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}