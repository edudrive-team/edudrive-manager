package com.edudrive.auth.domain.port;

import com.edudrive.users.domain.model.UserRole;
import java.time.LocalDateTime;

/** Prévenir les administrateurs d'une connexion du personnel hors horaires (§3.4.1). */
public interface OffHoursAlert {
  /** at : heure locale de l'école. */
  record Login(String fullName, UserRole role, LocalDateTime at) {}

  /** Rend la main sans attendre l'envoi. */
  void raise(Login login);
}
