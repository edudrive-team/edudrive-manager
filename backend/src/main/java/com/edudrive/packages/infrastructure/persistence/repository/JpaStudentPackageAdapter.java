package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.domain.model.*;
import com.edudrive.packages.domain.port.PackageLedgerEntries;
import com.edudrive.packages.domain.port.PackageOffers;
import com.edudrive.packages.domain.port.StudentPackages;
import com.edudrive.packages.infrastructure.persistence.entity.*;
import jakarta.persistence.EntityManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaStudentPackageAdapter implements StudentPackages {
  private final SpringDataStudentPackageRepository repository;
  private final EntityManager entities;
  private final NamedParameterJdbcTemplate jdbc;

  public JpaStudentPackageAdapter(
      SpringDataStudentPackageRepository repository,
      EntityManager entities,
      NamedParameterJdbcTemplate jdbc) {
    this.repository = repository;
    this.entities = entities;
    this.jdbc = jdbc;
  }

  @Override
  public Optional<StudentPackage> findActive(UUID studentId) {
    return repository
        .findByStudentIdAndStatus(studentId, PackageStatus.ACTIVE)
        .map(JpaStudentPackageAdapter::toDomain);
  }

  @Override
  public Optional<StudentPackage> findActiveForUpdate(UUID studentId) {
    return repository.findForUpdate(studentId, PackageStatus.ACTIVE).map(JpaStudentPackageAdapter::toDomain);
  }

  @Override
  public Optional<StudentPackage> findForUpdate(UUID packageId) {
    return repository.lockById(packageId).map(JpaStudentPackageAdapter::toDomain);
  }

  @Override
  public List<StudentPackage> history(UUID studentId) {
    return repository.findByStudentIdOrderByStartsOnDesc(studentId).stream()
        .map(JpaStudentPackageAdapter::toDomain)
        .toList();
  }

  @Override
  public void create(StudentPackage p) {
    var e = new StudentPackageEntity(p.id(), p.studentId(), p.offerId());
    copy(p, e);
    entities.persist(e);
    entities.flush(); // index unique « un seul ACTIVE » vérifié ici
  }

  @Override
  public void update(StudentPackage p) {
    var e = repository.findById(p.id()).orElseThrow();
    if (e.getVersion() != p.version())
      throw new OptimisticLockingFailureException("Forfait modifié entre-temps");
    copy(p, e);
    entities.flush();
  }

  private static void copy(StudentPackage p, StudentPackageEntity e) {
    e.set(
        p.status(), p.startsOn(), p.expiresOn(), p.totalMinutes(), p.heldMinutes(),
        p.consumedMinutes(), p.totalMockExams(), p.usedMockExams());
  }

  static StudentPackage toDomain(StudentPackageEntity e) {
    return new StudentPackage(
        e.getId(), e.getStudentId(), e.getOfferId(), e.getStatus(), e.getStartsOn(),
        e.getExpiresOn(), e.getTotalMinutes(), e.getHeldMinutes(), e.getConsumedMinutes(),
        e.getTotalMockExams(), e.getUsedMockExams(), e.getVersion());
  }

  // --- Vue d'ensemble (§3.3.2) en SQL : filtre calculé sur le solde et les dates ---

  private static final String AVAILABLE = "(p.total_minutes - p.held_minutes - p.consumed_minutes)";

  private static String filter(PackageAlert alert) {
    if (alert == null) return "";
    return switch (alert) {
      case EXPIRED -> " and p.expires_on < :today";
      case EXHAUSTED -> " and p.expires_on >= :today and " + AVAILABLE + " <= 0";
      case LOW_BALANCE ->
          " and p.expires_on >= :today and " + AVAILABLE + " > 0 and " + AVAILABLE + " <= :low";
      case EXPIRING_SOON ->
          " and p.expires_on >= :today and p.expires_on <= :soon and " + AVAILABLE + " > 0";
    };
  }

  private static MapSqlParameterSource params(
      LocalDate today, int low, int within, int page, int size) {
    return new MapSqlParameterSource()
        .addValue("today", today)
        .addValue("soon", today.plusDays(within))
        .addValue("low", low)
        .addValue("limit", size)
        .addValue("offset", (long) page * size);
  }

  private static final String FROM =
      " from student_packages p join users u on u.id = p.student_id"
          + " join package_offers o on o.id = p.offer_id where p.status = 'ACTIVE'";

  @Override
  @Transactional(readOnly = true)
  public List<Overview> overview(
      PackageAlert alert, LocalDate today, int low, int within, int page, int size) {
    return jdbc.query(
        "select p.*, u.first_name, u.last_name, o.name as offer_name"
            + FROM
            + filter(alert)
            + " order by p.expires_on, u.last_name, p.id limit :limit offset :offset",
        params(today, low, within, page, size),
        (rs, i) ->
            new Overview(
                rs.getObject("student_id", UUID.class),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("offer_name"),
                row(rs)));
  }

  @Override
  @Transactional(readOnly = true)
  public long countOverview(PackageAlert alert, LocalDate today, int low, int within) {
    Long count =
        jdbc.queryForObject(
            "select count(*)" + FROM + filter(alert),
            params(today, low, within, 0, 1),
            Long.class);
    return count == null ? 0 : count;
  }

  private static StudentPackage row(ResultSet rs) throws SQLException {
    return new StudentPackage(
        rs.getObject("id", UUID.class),
        rs.getObject("student_id", UUID.class),
        rs.getObject("offer_id", UUID.class),
        PackageStatus.valueOf(rs.getString("status")),
        rs.getObject("starts_on", LocalDate.class),
        rs.getObject("expires_on", LocalDate.class),
        rs.getInt("total_minutes"),
        rs.getInt("held_minutes"),
        rs.getInt("consumed_minutes"),
        rs.getInt("total_mock_exams"),
        rs.getInt("used_mock_exams"),
        rs.getLong("version"));
  }
}
