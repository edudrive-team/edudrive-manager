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
    requireCategory(d.licenseCategory());
    var offer = toOffer(UUID.randomUUID(), d);
    requireFreeName(offer);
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
    // Une offre d'une catégorie retirée doit pouvoir être corrigée ou désactivée.
    if (!d.licenseCategory().equals(before.licenseCategory())) requireCategory(d.licenseCategory());
    var offer = toOffer(id, d);
    requireFreeName(offer);
    offers.update(offer);
    audit.record(actor, "OFFER_UPDATED", "PACKAGE_OFFER", id, describe(before), describe(offer));
    return offer;
  }

  private void requireCategory(String category) {
    if (!categories.isCategoryOffered(category))
      throw new ApiException(
          ApiException.Kind.INVALID, "UNKNOWN_CATEGORY", "Catégorie de permis non proposée.");
  }

  /** Deux offres actives de même nom dans une catégorie seraient impossibles à distinguer. */
  private void requireFreeName(PackageOffer offer) {
    if (offer.active()
        && offers.findAll(true).stream()
            .anyMatch(
                o ->
                    !o.id().equals(offer.id())
                        && o.licenseCategory().equals(offer.licenseCategory())
                        && o.name().equalsIgnoreCase(offer.name())))
      throw new ApiException(
          ApiException.Kind.CONFLICT, "OFFER_NAME_TAKEN",
          "Un forfait actif de cette catégorie porte déjà ce nom.", "name");
  }

  private PackageOffer toOffer(UUID id, OfferDraft d) {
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
