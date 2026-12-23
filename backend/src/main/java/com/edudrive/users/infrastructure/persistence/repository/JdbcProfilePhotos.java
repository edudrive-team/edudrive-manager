package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.ProfilePhoto;
import com.edudrive.users.domain.port.ProfilePhotos;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Colonnes photo de users, hors entité : la photo ne change pas la version du compte. */
@Repository
@Transactional
public class JdbcProfilePhotos implements ProfilePhotos {
  private final JdbcTemplate jdbc;

  public JdbcProfilePhotos(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<ProfilePhoto> find(UUID userId) {
    return read(userId, "");
  }

  @Override
  public Optional<ProfilePhoto> replace(UUID userId, ProfilePhoto photo) {
    var old = read(userId, " for update");
    jdbc.update(
        "update users set photo_key = ?, photo_content_type = ?, photo_updated_at = ? where id = ?",
        photo.storageKey(), photo.contentType(), Timestamp.from(photo.updatedAt()), userId);
    return old;
  }

  @Override
  public Optional<ProfilePhoto> remove(UUID userId) {
    var old = read(userId, " for update");
    jdbc.update(
        "update users set photo_key = null, photo_content_type = null, photo_updated_at = null where id = ?",
        userId);
    return old;
  }

  private Optional<ProfilePhoto> read(UUID userId, String lock) {
    return jdbc
        .query(
            "select photo_key, photo_content_type, photo_updated_at from users where id = ?" + lock,
            (rs, i) ->
                rs.getString("photo_key") == null
                    ? null
                    : new ProfilePhoto(
                        rs.getString("photo_key"),
                        rs.getString("photo_content_type"),
                        rs.getTimestamp("photo_updated_at").toInstant()),
            userId)
        .stream()
        .filter(java.util.Objects::nonNull)
        .findFirst();
  }
}
