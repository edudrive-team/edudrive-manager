package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.ErasureRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ErasureRequests {
  /** false si la personne a déjà une demande ouverte. */
  boolean create(ErasureRequest request);

  Optional<ErasureRequest> findForUpdate(UUID id);

  Optional<ErasureRequest> openForUpdate(UUID userId);

  Optional<ErasureRequest> latestOf(UUID userId);

  /** Enregistre une décision ; false si la version a changé entre-temps. */
  boolean save(ErasureRequest request);

  /** Pour la liste de l'admin, avec le nom affiché de la personne. */
  record Listed(ErasureRequest request, String firstName, String lastName, String contact) {}

  List<Listed> list(ErasureRequest.Status status, int limit, int offset);

  long count(ErasureRequest.Status status);

  Optional<Listed> find(UUID id);
}
