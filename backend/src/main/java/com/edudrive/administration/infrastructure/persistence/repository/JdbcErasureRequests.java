package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.ErasureRequest;
import com.edudrive.administration.domain.port.ErasureRequests;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JdbcErasureRequests implements ErasureRequests {
  private static final String COLUMNS =
      "r.id, r.user_id, r.status, r.reason, r.requested_at, r.decided_by, r.decided_at, r.decision_reason, r.version";

  private final JdbcTemplate jdbc;

  public JdbcErasureRequests(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static ErasureRequest map(ResultSet rs) throws SQLException {
    return new ErasureRequest(
        rs.getObject("id", UUID.class),
        rs.getObject("user_id", UUID.class),
        ErasureRequest.Status.valueOf(rs.getString("status")),
        rs.getString("reason"),
        rs.getTimestamp("requested_at").toInstant(),
        rs.getObject("decided_by", UUID.class),
        rs.getTimestamp("decided_at") == null ? null : rs.getTimestamp("decided_at").toInstant(),
        rs.getString("decision_reason"),
        rs.getLong("version"));
  }

  @Override
  public boolean create(ErasureRequest r) {
    try {
      jdbc.update(
          "insert into erasure_requests (id, user_id, status, reason, requested_at) values (?, ?, 'REQUESTED', ?, ?)",
          r.id(), r.userId(), r.reason(), Timestamp.from(r.requestedAt()));
      return true;
    } catch (DuplicateKeyException alreadyOpen) {
      return false; // index unique partiel : une seule demande ouverte
    }
  }

  @Override
  public Optional<ErasureRequest> findForUpdate(UUID id) {
    return one("select " + COLUMNS + " from erasure_requests r where r.id = ? for update", id);
  }

  @Override
  public Optional<ErasureRequest> openForUpdate(UUID userId) {
    return one(
        "select " + COLUMNS + " from erasure_requests r where r.user_id = ? and r.status = 'REQUESTED' for update",
        userId);
  }

  @Override
  public Optional<ErasureRequest> latestOf(UUID userId) {
    return one(
        "select " + COLUMNS + " from erasure_requests r where r.user_id = ? order by r.requested_at desc limit 1",
        userId);
  }

  private Optional<ErasureRequest> one(String sql, Object arg) {
    return jdbc.query(sql, (rs, i) -> map(rs), arg).stream().findFirst();
  }

  @Override
  public boolean save(ErasureRequest r) {
    return jdbc.update(
            "update erasure_requests set status = ?, reason = ?, decided_by = ?, decided_at = ?,"
                + " decision_reason = ?, version = version + 1 where id = ? and version = ?",
            r.status().name(), r.reason(), r.decidedBy(),
            r.decidedAt() == null ? null : Timestamp.from(r.decidedAt()),
            r.decisionReason(), r.id(), r.version())
        == 1;
  }

  private static final String LISTED =
      "select " + COLUMNS + ", u.first_name, u.last_name, coalesce(u.email, u.phone) as contact"
          + " from erasure_requests r join users u on u.id = r.user_id";

  private static Listed listed(ResultSet rs) throws SQLException {
    return new Listed(map(rs), rs.getString("first_name"), rs.getString("last_name"), rs.getString("contact"));
  }

  @Override
  public List<Listed> list(ErasureRequest.Status status, int limit, int offset) {
    return status == null
        ? jdbc.query(LISTED + " order by r.requested_at desc limit ? offset ?", (rs, i) -> listed(rs), limit, offset)
        : jdbc.query(LISTED + " where r.status = ? order by r.requested_at desc limit ? offset ?",
            (rs, i) -> listed(rs), status.name(), limit, offset);
  }

  @Override
  public long count(ErasureRequest.Status status) {
    Long n = status == null
        ? jdbc.queryForObject("select count(*) from erasure_requests", Long.class)
        : jdbc.queryForObject("select count(*) from erasure_requests where status = ?", Long.class, status.name());
    return n == null ? 0 : n;
  }

  @Override
  public Optional<Listed> find(UUID id) {
    return jdbc.query(LISTED + " where r.id = ?", (rs, i) -> listed(rs), id).stream().findFirst();
  }
}
