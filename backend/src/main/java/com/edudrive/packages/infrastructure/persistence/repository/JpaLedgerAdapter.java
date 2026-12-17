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
public class JpaLedgerAdapter implements PackageLedgerEntries {
  private final SpringDataLedgerRepository repository;
  private final EntityManager entities;

  public JpaLedgerAdapter(SpringDataLedgerRepository repository, EntityManager entities) {
    this.repository = repository;
    this.entities = entities;
  }

  @Override
  public void append(LedgerEntry entry) {
    entities.persist(new LedgerEntryEntity(entry));
    entities.flush(); // command_id unique : un doublon échoue ici
  }

  @Override
  public Optional<LedgerEntry> findByCommand(UUID commandId) {
    return repository.findByCommandId(commandId).map(LedgerEntryEntity::toDomain);
  }

  @Override
  public Optional<LedgerEntry> findHold(UUID lessonId) {
    return repository
        .findByLesson(lessonId, List.of(LedgerEntry.Type.HOLD))
        .map(LedgerEntryEntity::toDomain);
  }

  @Override
  public Optional<LedgerEntry> findClosure(UUID lessonId) {
    return repository
        .findByLesson(lessonId, List.of(LedgerEntry.Type.RELEASE, LedgerEntry.Type.SETTLE))
        .map(LedgerEntryEntity::toDomain);
  }

  @Override
  public List<LedgerEntry> ofPackage(UUID studentPackageId, int limit) {
    return repository
        .findByStudentPackageIdOrderByCreatedAtDesc(studentPackageId, Limit.of(limit))
        .stream()
        .map(LedgerEntryEntity::toDomain)
        .toList();
  }
}
