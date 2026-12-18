package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.SchoolSettings;

public interface SchoolSettingsStore {
  SchoolSettings get();

  /** Écrit si la version en base est encore expectedVersion ; sinon false (modifiée entre-temps). */
  boolean save(SchoolSettings settings, long expectedVersion);
}
