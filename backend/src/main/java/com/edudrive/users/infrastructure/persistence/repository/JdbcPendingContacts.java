package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.ContactState;
import com.edudrive.users.domain.port.PendingContacts;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JdbcPendingContacts implements PendingContacts {
  /** Colonnes lues par {@link #state}, pour une table users nommée u. */
  static final String COLUMNS =
      "(select new_value from contact_changes c where c.user_id = u.id and c.type = 'EMAIL')"
          + " as pending_email,"
          + " (select new_value from contact_changes c where c.user_id = u.id and c.type = 'PHONE')"
          + " as pending_phone, u.invited_at, u.unverified";

  private final JdbcTemplate jdbc;

  public JdbcPendingContacts(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  static ContactState state(ResultSet rs) throws SQLException {
    var invitedAt = rs.getTimestamp("invited_at");
    return new ContactState(
        rs.getString("pending_email"),
        rs.getString("pending_phone"),
        invitedAt == null ? null : invitedAt.toInstant(),
        rs.getBoolean("unverified"));
  }

  @Override
  @Transactional(readOnly = true)
  public ContactState of(UUID userId) {
    return jdbc
        .query("select " + COLUMNS + " from users u where u.id = ?", (rs, i) -> state(rs), userId)
        .stream()
        .findFirst()
        .orElse(ContactState.NONE);
  }

  @Override
  public void request(UUID userId, Type type, String newValue, Instant at) {
    jdbc.update(
        "insert into contact_changes (user_id, type, new_value, requested_at) values (?, ?, ?, ?)"
            + " on conflict (user_id, type)"
            + " do update set new_value = excluded.new_value, requested_at = excluded.requested_at",
        userId, type.name(), newValue, Timestamp.from(at));
  }

  @Override
  public void remove(UUID userId, Type type) {
    jdbc.update(
        "delete from contact_changes where user_id = ? and type = ?", userId, type.name());
  }

  @Override
  public void invited(UUID userId, Instant at) {
    jdbc.update("update users set invited_at = ? where id = ?", Timestamp.from(at), userId);
  }
}
