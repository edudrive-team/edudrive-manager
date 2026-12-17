package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.UserAccounts;
import com.edudrive.users.infrastructure.persistence.UserMapper;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class JpaUserAccountsAdapter implements UserAccounts {
  private final SpringDataUserRepository repository;

  public JpaUserAccountsAdapter(SpringDataUserRepository repository) {
    this.repository = repository;
  }

  @Override
  public Optional<UserAccount> findById(UUID id) {
    return repository.findById(id).map(UserMapper::toDomain);
  }

  @Override
  public Optional<UserAccount> findByIdentifier(String identifier) {
    String value = identifier.trim();
    var found =
        value.contains("@")
            ? repository.findByEmail(value)
            : repository.findByPhone(value.replaceAll("[\\s.-]", ""));
    return found.map(UserMapper::toDomain);
  }

  @Override
  @Transactional
  public Optional<UserAccount> findForUpdate(UUID id) {
    return repository.findForUpdate(id).map(UserMapper::toDomain);
  }

  @Override
  @Transactional
  public void saveLoginGuard(UUID id, LoginGuard guard) {
    repository.updateLoginGuard(id, guard.failedAttempts(), guard.lockedUntil());
  }
}
