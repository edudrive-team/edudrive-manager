package com.edudrive.auth.application.service;

import com.edudrive.users.domain.model.AccountDeactivated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Compte désactivé ou verrouillé : ses sessions sont fermées dans la même transaction. */
@Component
public class SessionTermination {
  private final RefreshTokenService refreshTokens;

  public SessionTermination(RefreshTokenService refreshTokens) {
    this.refreshTokens = refreshTokens;
  }

  @EventListener
  public void on(AccountDeactivated event) {
    refreshTokens.revokeAll(event.userId());
  }
}
