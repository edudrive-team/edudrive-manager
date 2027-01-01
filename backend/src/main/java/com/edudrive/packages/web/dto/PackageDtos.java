package com.edudrive.packages.web.dto;

import com.edudrive.packages.application.service.PackageService.OverviewPage;
import com.edudrive.packages.application.service.PackageService.PackageDetails;
import com.edudrive.packages.domain.model.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Entrées et vues des forfaits, séparées des entités. */
public final class PackageDtos {
  private PackageDtos() {}

  /** Les espaces autour d'un motif ne comptent pas dans sa longueur minimale. */
  private static String strip(String reason) {
    return reason == null ? null : reason.strip();
  }

  public record OfferInput(
      @NotBlank @Size(max = 150) String name,
      @NotBlank @Size(max = 30) String licenseCategory,
      @NotNull @Min(30) @Max(60_000) Integer drivingMinutes,
      @NotNull @Min(0) @Max(100) Integer mockExams,
      @NotNull @Min(1) @Max(1_095) Integer validityDays,
      @NotNull Boolean active) {}

  public record OfferView(
      UUID id,
      String name,
      String licenseCategory,
      int drivingMinutes,
      int mockExams,
      int validityDays,
      boolean active) {
    public static OfferView of(PackageOffer o) {
      return new OfferView(
          o.id(), o.name(), o.licenseCategory(), o.drivingMinutes(), o.mockExams(),
          o.validityDays(), o.active());
    }
  }

  /** startsOn facultatif : aujourd'hui par défaut. */
  public record AssignInput(@NotNull UUID offerId, LocalDate startsOn) {}

  public record ExtensionInput(
      @NotNull LocalDate newExpiresOn, @NotBlank @Size(min = 3, max = 255) String reason) {
    public ExtensionInput {
      reason = strip(reason);
    }
  }

  /** minutes positif pour ajouter, négatif pour retirer. */
  public record AdjustmentInput(
      @NotNull @Min(-60_000) @Max(60_000) Integer minutes,
      @NotBlank @Size(min = 3, max = 255) String reason) {
    public AdjustmentInput {
      reason = strip(reason);
    }
  }

  public record PackageView(
      UUID id,
      UUID studentId,
      UUID offerId,
      String offerName,
      String licenseCategory,
      PackageStatus status,
      LocalDate startsOn,
      LocalDate expiresOn,
      int totalMinutes,
      int heldMinutes,
      int consumedMinutes,
      int availableMinutes,
      int totalMockExams,
      int usedMockExams,
      Set<PackageAlert> alerts,
      long version) {
    public static PackageView of(PackageDetails d) {
      var p = d.pkg();
      return new PackageView(
          p.id(), p.studentId(), p.offerId(), d.offer().name(), d.offer().licenseCategory(),
          d.status(), p.startsOn(), p.expiresOn(), p.totalMinutes(), p.heldMinutes(),
          p.consumedMinutes(), Math.max(0, p.availableMinutes()), p.totalMockExams(),
          p.usedMockExams(), d.alerts(), p.version());
    }
  }

  public record LedgerView(
      UUID id,
      LedgerEntry.Type type,
      int minutesDelta,
      UUID lessonId,
      String reason,
      UUID authorId,
      Instant createdAt) {
    public static LedgerView of(LedgerEntry e) {
      return new LedgerView(
          e.id(), e.type(), e.minutesDelta(), e.lessonId(), e.reason(), e.authorId(),
          e.createdAt());
    }
  }

  public record OverviewItem(UUID studentId, String firstName, String lastName, PackageView pkg) {}

  public record OverviewView(List<OverviewItem> items, long total, int page, int size) {
    public static OverviewView of(OverviewPage p) {
      return new OverviewView(
          p.items().stream()
              .map(
                  r ->
                      new OverviewItem(
                          r.studentId(), r.firstName(), r.lastName(), PackageView.of(r.pkg())))
              .toList(),
          p.total(),
          p.page(),
          p.size());
    }
  }
}
