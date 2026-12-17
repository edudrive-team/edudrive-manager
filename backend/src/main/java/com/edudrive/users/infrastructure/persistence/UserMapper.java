package com.edudrive.users.infrastructure.persistence;

import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.infrastructure.persistence.entity.UserEntity;

public final class UserMapper {
  private UserMapper() {}

  public static UserAccount toDomain(UserEntity e) {
    return new UserAccount(
        e.getId(),
        e.getEmail(),
        e.getPhone(),
        e.getPasswordHash(),
        e.getFirstName(),
        e.getLastName(),
        e.getRole(),
        e.getStatus(),
        new LoginGuard(e.getFailedLoginAttempts(), e.getLockedUntil()),
        e.getVersion());
  }
}
