package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.AuditQuery;
import com.edudrive.administration.domain.model.AuditRecord;
import com.edudrive.administration.domain.port.AuditLog;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Lecture du journal en SQL : seuls des SELECT, filtres paramétrés (pas de concaténation de valeurs). */
@Repository
@Transactional(readOnly = true)
public class JdbcAuditLog implements AuditLog {
  private static final String COLUMNS =
      "select a.id, a.occurred_at, a.actor_id, a.actor_ip, a.module, a.action, a.entity_type,"
          + " a.entity_id, a.old_values::text as old_values, a.new_values::text as new_values,"
          + " u.first_name, u.last_name, u.email, u.role";
  private static final String FROM =
      " from audit_logs a left join users u on u.id = a.actor_id where true";

  private final NamedParameterJdbcTemplate jdbc;

  @Override
  public Optional<java.time.Instant> lastOccurrence(String action, String entityId) {
    Timestamp last =
        jdbc.queryForObject(
            "select max(occurred_at) from audit_logs where entity_id = :entity and action = :action",
            new MapSqlParameterSource().addValue("entity", entityId).addValue("action", action),
            Timestamp.class);
    return Optional.ofNullable(last).map(Timestamp::toInstant);
  }

  public JdbcAuditLog(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public AuditQuery.Page search(AuditQuery q) {
    var where = new StringBuilder();
    var params = new MapSqlParameterSource();
    filter(where, params, "a.occurred_at >= :from", "from", q.from() == null ? null : Timestamp.from(q.from()));
    filter(where, params, "a.occurred_at < :to", "to", q.to() == null ? null : Timestamp.from(q.to()));
    filter(where, params, "a.actor_id = :actorId", "actorId", q.actorId());
    filter(where, params, "a.module = :module", "module", q.module());
    filter(where, params, "a.action = :action", "action", q.action());
    filter(where, params, "a.entity_type = :entityType", "entityType", q.entityType());
    filter(where, params, "a.entity_id = :entityId", "entityId", q.entityId());

    Long total = jdbc.queryForObject("select count(*)" + FROM + where, params, Long.class);
    params.addValue("limit", q.size()).addValue("offset", (long) q.page() * q.size());
    List<AuditRecord> items =
        jdbc.query(
            COLUMNS + FROM + where
                + " order by a.occurred_at desc, a.seq desc limit :limit offset :offset",
            params,
            (rs, i) -> row(rs));
    return new AuditQuery.Page(items, total == null ? 0 : total, q.page(), q.size());
  }

  @Override
  public Optional<AuditRecord> find(UUID id) {
    return jdbc
        .query(COLUMNS + FROM + " and a.id = :id", new MapSqlParameterSource("id", id), (rs, i) -> row(rs))
        .stream()
        .findFirst();
  }

  @Override
  public AuditQuery.Facets facets() {
    var none = new MapSqlParameterSource();
    return new AuditQuery.Facets(
        jdbc.queryForList("select distinct module from audit_logs order by 1", none, String.class),
        jdbc.queryForList("select distinct action from audit_logs order by 1", none, String.class),
        jdbc.queryForList(
            "select distinct entity_type from audit_logs where entity_type is not null order by 1",
            none,
            String.class));
  }

  private static void filter(
      StringBuilder where, MapSqlParameterSource params, String clause, String name, Object value) {
    if (value == null) return;
    where.append(" and ").append(clause);
    params.addValue(name, value);
  }

  private static AuditRecord row(ResultSet rs) throws SQLException {
    UUID actorId = rs.getObject("actor_id", UUID.class);
    var actor =
        actorId == null
            ? null
            : new AuditRecord.Actor(
                actorId,
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("role"));
    return new AuditRecord(
        rs.getObject("id", UUID.class),
        rs.getTimestamp("occurred_at").toInstant(),
        actor,
        rs.getString("actor_ip"),
        rs.getString("module"),
        rs.getString("action"),
        rs.getString("entity_type"),
        rs.getString("entity_id"),
        rs.getString("old_values"),
        rs.getString("new_values"));
  }
}
