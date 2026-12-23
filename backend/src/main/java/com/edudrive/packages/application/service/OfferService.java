package com.edudrive.packages.application.service;

import com.edudrive.packages.domain.model.PackageOffer;
import com.edudrive.packages.domain.port.PackageOffers;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.port.StudentProfiles;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalogue des forfaits (cahier §3.4.2), géré par l'administrateur. */
@Service
@Transactional
public class OfferService {
  public record OfferDraft(
      String name,
      String licenseCategory,
      int drivingMinutes,
      int mockExams,
      int validityDays,
      boolean active) {}

  private final PackageOffers offers;
  private final StudentProfiles categories;
  private final PackageAudit audit;

  public OfferService(PackageOffers offers, StudentProfiles categories, PackageAudit audit) {
    this.offers = offers;
    this.categories = categories;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public List<PackageOffer> list(boolean activeOnly) {
    return offers.findAll(activeOnly);
  }

  public PackageOffer create(UUID actor, OfferDraft d) {
    var offer = toOffer(UUID.randomUUID(), d);
    offers.create(offer);
    audit.record(actor, "OFFER_CREATED", "PACKAGE_OFFER", offer.id(), null, describe(offer));
    return offer;
  }

  /** Les forfaits déjà attribués gardent les quantités copiées à leur attribution. */
  public PackageOffer update(UUID actor, UUID id, OfferDraft d) {
    var before =
        offers
            .find(id)
            .orElseThrow(
                () ->
                    new ApiException(
                        ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Forfait introuvable."));
    var offer = toOffer(id, d);
    offers.update(offer);
    audit.record(actor, "OFFER_UPDATED", "PACKAGE_OFFER", id, describe(before), describe(offer));
    return offer;
  }

  private PackageOffer toOffer(UUID id, OfferDraft d) {
    if (!categories.isCategoryOffered(d.licenseCategory()))
      throw new ApiException(
          ApiException.Kind.INVALID, "UNKNOWN_CATEGORY", "Catégorie de permis non proposée.");
    return new PackageOffer(
        id, d.name().trim(), d.licenseCategory(), d.drivingMinutes(), d.mockExams(),
        d.validityDays(), d.active());
  }

  private static Map<String, Object> describe(PackageOffer o) {
    return Map.of(
        "name", o.name(),
        "licenseCategory", o.licenseCategory(),
        "drivingMinutes", o.drivingMinutes(),
        "mockExams", o.mockExams(),
        "validityDays", o.validityDays(),
        "active", o.active());
  }
}
