package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.UserAccounts;
import com.edudrive.users.infrastructure.persistence.UserMapper;
import com.edudrive.users.infrastructure.persistence.entity.UserEntity;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class JpaUserAccountsAdapter implements UserAccounts {
  private final SpringDataUserRepository repository;

  private final EntityManager entities;

  public JpaUserAccountsAdapter(SpringDataUserRepository repository, EntityManager entities) {
    this.repository = repository;
    this.entities = entities;
  }

  @Override
  public Optional<UserAccount> findById(UUID id) {
    return repository.findById(id).map(UserMapper::toDomain);
  }

  @Override
  public Optional<UserAccount> findByIdentifier(String identifier) {
    return ContactIdentifier.parseExisting(identifier)
        .flatMap(
            contact ->
                switch (contact.type()) {
                  case EMAIL -> repository.findByEmail(contact.value());
                  case PHONE -> repository.findByPhone(contact.value());
                })
        .map(UserMapper::toDomain);
  }

  @Override
  public boolean teaches(UUID instructorId, String licenseCategory) {
    return repository.teaches(instructorId, licenseCategory);
  }

  @Override
  @Transactional
  public Optional<UserAccount> findForUpdate(UUID id) {
    return repository.findForUpdate(id).map(UserMapper::toDomain);
  }

  @Override
  @Transactional
  public void create(UserAccount a) {
    // persist et non save : l'identifiant est fourni, save() tenterait une fusion.
    entities.persist(
        new UserEntity(
            a.id(),
            a.email(),
            a.phone(),
            a.passwordHash(),
            a.firstName(),
            a.lastName(),
            a.role(),
            a.status()));
    entities.flush();
  }

  @Override
  @Transactional
  public void updatePending(UUID id, String passwordHash, String firstName, String lastName) {
    repository.updatePending(id, passwordHash, firstName, lastName);
  }

  @Override
  public boolean invited(UUID id) {
    return repository.invited(id);
  }

  @Override
  public boolean hasPassword(UUID id) {
    return repository.hasPassword(id);
  }

  @Override
  @Transactional
  public void forgetPassword(UUID id) {
    repository.forgetPassword(id);
  }

  @Override
  @Transactional
  public void activate(UUID id) {
    repository.activate(id);
  }

  @Override
  @Transactional
  public void deletePending(UUID id) {
    repository.deletePending(id);
  }

  @Override
  @Transactional
  public void updatePassword(UUID id, String passwordHash) {
    repository.updatePassword(id, passwordHash);
  }

  @Override
  @Transactional
  public void saveLoginGuard(UUID id, LoginGuard guard) {
    repository.updateLoginGuard(id, guard.failedAttempts(), guard.lockedUntil());
  }
}
