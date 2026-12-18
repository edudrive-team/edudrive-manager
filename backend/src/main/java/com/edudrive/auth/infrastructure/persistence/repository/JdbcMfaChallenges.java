package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.domain.model.MfaChallenge;
import com.edudrive.auth.domain.port.MfaChallenges;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JdbcMfaChallenges implements MfaChallenges {
  private final JdbcTemplate jdbc;

  public JdbcMfaChallenges(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void create(MfaChallenge c, String tokenHash, Instant createdAt) {
    // Les défis expirés de ce compte ne servent plus : on les retire au passage.
    jdbc.update(
        "delete from mfa_challenges where user_id = ? and (expires_at < ? or used_at is not null)",
        c.userId(), Timestamp.from(createdAt));
    jdbc.update(
        "insert into mfa_challenges (id, user_id, token_hash, purpose, created_at, expires_at)"
            + " values (?, ?, ?, ?, ?, ?)",
        c.id(), c.userId(), tokenHash, c.purpose().name(),
        Timestamp.from(createdAt), Timestamp.from(c.expiresAt()));
  }

  @Override
  public Optional<MfaChallenge> findByTokenHash(String tokenHash) {
    return jdbc.query(
            "select id, user_id, purpose, expires_at, used_at from mfa_challenges where token_hash = ?",
            (rs, i) ->
                new MfaChallenge(
                    rs.getObject(1, UUID.class),
                    rs.getObject(2, UUID.class),
                    MfaChallenge.Purpose.valueOf(rs.getString(3)),
                    rs.getTimestamp(4).toInstant(),
                    rs.getTimestamp(5) == null ? null : rs.getTimestamp(5).toInstant()),
            tokenHash)
        .stream()
        .findFirst();
  }

  @Override
  public boolean markUsed(UUID id, Instant now) {
    return jdbc.update(
            "update mfa_challenges set used_at = ? where id = ? and used_at is null and expires_at > ?",
            Timestamp.from(now), id, Timestamp.from(now))
        == 1;
  }
}
