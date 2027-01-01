package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.*;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.infrastructure.persistence.entity.UserEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recherches en SQL (filtres facultatifs, jointure compte et dossier) ; modifications par les entités
 * JPA, sous verrou de ligne, pour profiter du numéro de version.
 */
@Repository
@Transactional
public class JdbcAccountDirectory implements AccountDirectory {
  private static final String ACCOUNT_COLUMNS =
      "u.id, u.email, u.phone, u.first_name, u.last_name, u.role, u.status,"
          + " u.failed_login_attempts, u.locked_until, u.version, "
          + JdbcPendingContacts.COLUMNS;

  private final NamedParameterJdbcTemplate jdbc;
  private final EntityManager entities;
  private final SpringDataUserRepository users;
  private final Clock clock;

  public JdbcAccountDirectory(
      NamedParameterJdbcTemplate jdbc,
      EntityManager entities,
      SpringDataUserRepository users,
      Clock clock) {
    this.jdbc = jdbc;
    this.entities = entities;
    this.users = users;
    this.clock = clock;
  }

  @Override
  @Transactional(readOnly = true)
  public PageResult<StudentRecord> searchStudents(StudentSearch s) {
    var params = new MapSqlParameterSource();
    var where = new StringBuilder(" where u.role = 'STUDENT'");
    text(where, params, s.text());
    if (s.status() != null) {
      where.append(" and p.status = :status");
      params.addValue("status", s.status().name());
    }
    if (s.licenseCategory() != null) {
      where.append(" and p.license_category = :category");
      params.addValue("category", s.licenseCategory());
    }
    if (s.referentInstructorId() != null) {
      where.append(" and p.referent_instructor_id = :referent");
      params.addValue("referent", s.referentInstructorId());
    }
    String from = " from users u join student_profiles p on p.user_id = u.id" + where;
    return page(
        "select " + ACCOUNT_COLUMNS + ", p.license_category, p.referent_instructor_id,"
            + " p.status as student_status" + from,
        "select count(*)" + from,
        params,
        s.page(),
        s.size(),
        (rs, i) ->
            new StudentRecord(
                account(rs),
                new StudentProfile(
                    rs.getObject("id", UUID.class),
                    rs.getString("license_category"),
                    rs.getObject("referent_instructor_id", UUID.class),
                    StudentStatus.valueOf(rs.getString("student_status"))),
                JdbcPendingContacts.state(rs)));
  }

  @Override
  @Transactional(readOnly = true)
  public PageResult<StaffRecord> searchStaff(UserRole role, String text, int page, int size) {
    var params = new MapSqlParameterSource();
    var where = new StringBuilder(" where u.role <> 'STUDENT'");
    if (role != null) {
      where.append(" and u.role = :role");
      params.addValue("role", role.name());
    }
    text(where, params, text);
    return page(
        "select " + ACCOUNT_COLUMNS + ", " + CATEGORIES + " from users u" + where,
        "select count(*) from users u" + where,
        params,
        page,
        size,
        (rs, i) -> staff(rs));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<StaffRecord> findStaff(UUID id) {
    return jdbc
        .query(
            "select " + ACCOUNT_COLUMNS + ", " + CATEGORIES + " from users u"
                + " where u.id = :id and u.role <> 'STUDENT'",
            Map.of("id", id),
            (rs, i) -> staff(rs))
        .stream()
        .findFirst();
  }

  @Override
  @Transactional(readOnly = true)
  public List<StaffRecord> activeInstructors(String licenseCategory) {
    var params = new MapSqlParameterSource();
    var where = new StringBuilder(" where u.role = 'INSTRUCTOR' and u.status = 'ACTIVE'");
    if (licenseCategory != null) {
      where.append(
          " and exists (select 1 from instructor_categories c"
              + " where c.instructor_id = u.id and c.license_category = :category)");
      params.addValue("category", licenseCategory);
    }
    return jdbc.query(
        "select " + ACCOUNT_COLUMNS + ", " + CATEGORIES + " from users u" + where
            + " order by u.last_name, u.first_name, u.id",
        params,
        (rs, i) -> staff(rs));
  }

  @Override
  public boolean updateContact(UUID id, long expectedVersion, ContactChange c) {
    return lockedAt(id, expectedVersion)
        .map(
            u -> {
              u.update(c.firstName(), c.lastName(), c.email(), c.phone(), now());
              entities.flush(); // contraintes d'unicité vérifiées ici
              return true;
            })
        .orElse(false);
  }

  @Override
  public boolean touch(UUID id, long expectedVersion) {
    return lockedAt(id, expectedVersion)
        .map(
            u -> {
              u.touch(now());
              return true;
            })
        .orElse(false);
  }

  @Override
  public void changeStatus(UUID id, UserStatus status) {
    users.findById(id).orElseThrow().changeStatus(status, now());
  }

  @Override
  public void replaceCategories(UUID instructorId, Set<String> categories) {
    jdbc.update(
        "delete from instructor_categories where instructor_id = :id", Map.of("id", instructorId));
    for (String category : categories)
      jdbc.update(
          "insert into instructor_categories (instructor_id, license_category)"
              + " values (:id, :category)",
          Map.of("id", instructorId, "category", category));
  }

  private static final String CATEGORIES =
      "(select string_agg(c.license_category, ',' order by c.license_category)"
          + " from instructor_categories c where c.instructor_id = u.id) as categories";

  private Optional<UserEntity> lockedAt(
      UUID id, long expectedVersion) {
    var entity =
        entities.find(
            UserEntity.class,
            id,
            LockModeType.PESSIMISTIC_WRITE);
    return Optional.ofNullable(entity).filter(u -> u.getVersion() == expectedVersion);
  }

  private Instant now() {
    return clock.instant();
  }

  /** Recherche sur nom, prénom, email ou téléphone, sans tenir compte de la casse. */
  private static void text(StringBuilder where, MapSqlParameterSource params, String text) {
    if (text == null || text.isBlank()) return;
    where.append(
        " and (lower(u.first_name) like :text or lower(u.last_name) like :text"
            + " or lower(coalesce(u.email, '')) like :text or coalesce(u.phone, '') like :text)");
    String escaped = text.trim().toLowerCase(Locale.ROOT).replaceAll("([\\\\%_])", "\\\\$1");
    params.addValue("text", "%" + escaped + "%");
  }

  private <T> PageResult<T> page(
      String select,
      String count,
      MapSqlParameterSource params,
      int page,
      int size,
      org.springframework.jdbc.core.RowMapper<T> mapper) {
    params.addValue("limit", size).addValue("offset", (long) page * size);
    List<T> items =
        jdbc.query(
            select + " order by u.last_name, u.first_name, u.id limit :limit offset :offset",
            params,
            mapper);
    Long total = jdbc.queryForObject(count, params, Long.class);
    return new PageResult<>(items, total == null ? 0 : total, page, size);
  }

  /** Le hachage du mot de passe n'est jamais lu par ces recherches. */
  private static UserAccount account(ResultSet rs) throws SQLException {
    var lockedUntil = rs.getTimestamp("locked_until");
    return new UserAccount(
        rs.getObject("id", UUID.class),
        rs.getString("email"),
        rs.getString("phone"),
        null,
        rs.getString("first_name"),
        rs.getString("last_name"),
        UserRole.valueOf(rs.getString("role")),
        UserStatus.valueOf(rs.getString("status")),
        new LoginGuard(
            rs.getInt("failed_login_attempts"),
            lockedUntil == null ? null : lockedUntil.toInstant()),
        rs.getLong("version"));
  }

  private static StaffRecord staff(ResultSet rs) throws SQLException {
    String categories = rs.getString("categories");
    return new StaffRecord(
        account(rs),
        categories == null
            ? new TreeSet<>()
            : new TreeSet<>(Arrays.asList(categories.split(","))),
        JdbcPendingContacts.state(rs));
  }
}
