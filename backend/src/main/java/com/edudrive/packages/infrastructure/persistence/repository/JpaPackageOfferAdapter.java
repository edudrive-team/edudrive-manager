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
public class JpaPackageOfferAdapter implements PackageOffers {
  private final SpringDataOfferRepository repository;
  private final EntityManager entities;

  public JpaPackageOfferAdapter(SpringDataOfferRepository repository, EntityManager entities) {
    this.repository = repository;
    this.entities = entities;
  }

  @Override
  public Optional<PackageOffer> find(UUID id) {
    return repository.findById(id).map(JpaPackageOfferAdapter::toDomain);
  }

  @Override
  public List<PackageOffer> findAll(boolean activeOnly) {
    return (activeOnly
            ? repository.findByActiveTrueOrderByLicenseCategoryAscNameAsc()
            : repository.findAllByOrderByLicenseCategoryAscNameAsc())
        .stream()
        .map(JpaPackageOfferAdapter::toDomain)
        .toList();
  }

  @Override
  public void create(PackageOffer o) {
    var e = new PackageOfferEntity(o.id());
    copy(o, e);
    entities.persist(e);
  }

  @Override
  public void update(PackageOffer o) {
    copy(o, repository.findById(o.id()).orElseThrow());
  }

  private static void copy(PackageOffer o, PackageOfferEntity e) {
    e.set(
        o.name(), o.licenseCategory(), o.drivingMinutes(), o.mockExams(), o.validityDays(),
        o.active());
  }

  static PackageOffer toDomain(PackageOfferEntity e) {
    return new PackageOffer(
        e.getId(), e.getName(), e.getLicenseCategory(), e.getDrivingMinutes(),
        e.getMockExams(), e.getValidityDays(), e.isActive());
  }
}
