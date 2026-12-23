package com.edudrive.packages.domain.port;

import com.edudrive.packages.domain.model.PackageOffer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PackageOffers {
  Optional<PackageOffer> find(UUID id);

  List<PackageOffer> findAll(boolean activeOnly);

  void create(PackageOffer offer);

  void update(PackageOffer offer);
}
