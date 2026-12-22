package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.infrastructure.persistence.entity.AuditLogEntity;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Repository
@Transactional
public class JpaAuditTrailAdapter implements AuditTrail {
  private final EntityManager entities;
  private final Clock clock;

  public JpaAuditTrailAdapter(EntityManager entities, Clock clock) {
    this.entities = entities;
    this.clock = clock;
  }

  @Override
  public void record(AuditEntry e) {
    entities.persist(
        new AuditLogEntity(
            UUID.randomUUID(),
            clock.instant(),
            e.actor(),
            clientIp(),
            e.module(),
            e.action(),
            e.entityType(),
            e.entityId(),
            e.oldValues(),
            e.newValues()));
  }

  /**
   * Adresse de la connexion réseau. X-Forwarded-For n'est pas lu ici : le client peut l'inventer.
   * Null hors requête HTTP (tâche planifiée).
   */
  private static String clientIp() {
    if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a))
      return null;
    String ip = a.getRequest().getRemoteAddr();
    if (ip == null) return null;
    int zone = ip.indexOf('%'); // IPv6 locale : fe80::1%eth0
    return zone < 0 ? ip : ip.substring(0, zone);
  }
}
