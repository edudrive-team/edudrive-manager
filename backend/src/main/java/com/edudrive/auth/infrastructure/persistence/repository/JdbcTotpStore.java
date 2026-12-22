package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.domain.model.TotpState;
import com.edudrive.auth.domain.port.TotpStore;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Colonnes TOTP de users et codes de secours ; mises à jour conditionnelles contre le rejeu. */
@Repository
@Transactional
public class JdbcTotpStore implements TotpStore {
  private final JdbcTemplate jdbc;

  public JdbcTotpStore(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public TotpState state(UUID userId) {
    return jdbc.query(
            "select totp_secret, totp_enabled, totp_last_step from users where id = ?",
            (rs, i) ->
                new TotpState(
                    rs.getString(1), rs.getBoolean(2), (Long) rs.getObject(3, Long.class)),
            userId)
        .stream()
        .findFirst()
        .orElse(TotpState.NONE);
  }

  @Override
  public void savePending(UUID userId, String encryptedSecret) {
    jdbc.update(
        "update users set totp_secret = ?, totp_enabled = false, totp_last_step = null where id = ?",
        encryptedSecret, userId);
  }

  @Override
  public void enable(UUID userId, long step) {
    jdbc.update(
        "update users set totp_enabled = true, totp_last_step = ? where id = ? and totp_secret is not null",
        step, userId);
  }

  @Override
  public boolean acceptStep(UUID userId, long step) {
    // Condition dans l'UPDATE : deux requêtes simultanées avec le même code, une seule passe.
    return jdbc.update(
            "update users set totp_last_step = ? where id = ? and totp_enabled"
                + " and (totp_last_step is null or totp_last_step < ?)",
            step, userId, step)
        == 1;
  }

  @Override
  public void reset(UUID userId) {
    jdbc.update(
        "update users set totp_secret = null, totp_enabled = false, totp_last_step = null where id = ?",
        userId);
    jdbc.update("delete from totp_recovery_codes where user_id = ?", userId);
  }

  @Override
  public void replaceRecoveryCodes(UUID userId, List<String> hashes) {
    jdbc.update("delete from totp_recovery_codes where user_id = ?", userId);
    for (String h : hashes)
      jdbc.update(
          "insert into totp_recovery_codes (id, user_id, code_hash) values (?, ?, ?)",
          UUID.randomUUID(), userId, h);
  }

  @Override
  public boolean consumeRecoveryCode(UUID userId, String hash) {
    return jdbc.update(
            "update totp_recovery_codes set used_at = now()"
                + " where user_id = ? and code_hash = ? and used_at is null",
            userId, hash)
        == 1;
  }

  @Override
  public int remainingRecoveryCodes(UUID userId) {
    Integer n = jdbc.queryForObject(
        "select count(*) from totp_recovery_codes where user_id = ? and used_at is null", Integer.class, userId);
    return n == null ? 0 : n;
  }
}
