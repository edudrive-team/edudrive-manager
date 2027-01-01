package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.domain.model.OAuthProvider;
import com.edudrive.auth.domain.port.OAuthIdentities;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JdbcOAuthIdentities implements OAuthIdentities {
  private final JdbcTemplate jdbc;

  public JdbcOAuthIdentities(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<UUID> findUserId(OAuthProvider provider, String subject) {
    return jdbc
        .queryForList(
            "select user_id from oauth_identities where provider = ? and subject = ?",
            UUID.class, provider.name(), subject)
        .stream()
        .findFirst();
  }

  @Override
  public Optional<String> findSubject(OAuthProvider provider, UUID userId) {
    return jdbc
        .queryForList(
            "select subject from oauth_identities where provider = ? and user_id = ?",
            String.class, provider.name(), userId)
        .stream()
        .findFirst();
  }

  @Override
  public void link(OAuthProvider provider, String subject, UUID userId) {
    jdbc.update(
        "insert into oauth_identities (provider, subject, user_id) values (?, ?, ?)",
        provider.name(), subject, userId);
  }
}
