package com.edudrive.users.domain.port;

import java.util.UUID;

/** Indique si la formation pratique d'un élève a commencé à être engagée. */
public interface ConfirmedLessons {
  /** Vrai dès qu'une leçon a été confirmée, même si elle a été annulée ensuite. */
  boolean existFor(UUID studentId);
}
