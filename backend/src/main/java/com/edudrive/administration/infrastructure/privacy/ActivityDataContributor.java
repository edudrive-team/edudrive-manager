package com.edudrive.administration.infrastructure.privacy;

import com.edudrive.administration.domain.port.PersonalDataContributor;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * M1 : traces du journal d'audit qui concernent la personne (ses connexions, ses actions, les
 * actions faites sur son compte). L'adresse IP n'est donnée que pour ses propres actions ; les
 * valeurs avant/après ne sont pas reprises (elles peuvent viser d'autres personnes).
 */
@Component
public class ActivityDataContributor implements PersonalDataContributor {
  private final JdbcTemplate jdbc;

  public ActivityDataContributor(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String domain() {
    return "ACTIVITY";
  }

  @Override
  public Map<String, Object> export(UUID userId) {
    var rows =
        jdbc.queryForList(
            "select occurred_at, module, action, (actor_id = ?) as by_me,"
                + " case when actor_id = ? then actor_ip end as ip"
                + " from audit_logs where actor_id = ? or entity_id = ? order by occurred_at",
            userId, userId, userId, userId.toString());
    return rows.isEmpty() ? Map.of() : Map.of("events", JdbcRows.clean(rows));
  }
}
