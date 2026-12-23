package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.ProfilePhoto;
import java.util.Optional;
import java.util.UUID;

public interface ProfilePhotos {
  Optional<ProfilePhoto> find(UUID userId);

  /** Remplace la photo ; renvoie l'ancienne, à supprimer du stockage après validation. */
  Optional<ProfilePhoto> replace(UUID userId, ProfilePhoto photo);

  Optional<ProfilePhoto> remove(UUID userId);
}
