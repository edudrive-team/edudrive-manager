package com.edudrive.packages.web.controller;

import static com.edudrive.packages.web.dto.PackageDtos.*;

import com.edudrive.packages.application.service.OfferService;
import com.edudrive.packages.application.service.OfferService.OfferDraft;
import com.edudrive.packages.application.service.PackageService;
import com.edudrive.packages.domain.model.PackageAlert;
import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Catalogue (§3.4.2 : modification par l'admin seul) et forfaits des élèves (§3.3.2 : secrétariat
 * et admin). Règles d'accès dans SecurityConfig.
 */
@RestController
@Validated
@RequestMapping("/api/v1/admin")
@Tag(name = "M1 - Forfaits")
@SecurityRequirement(name = "bearerAuth")
public class PackageAdminController {
  private final OfferService offers;
  private final PackageService packages;

  public PackageAdminController(OfferService offers, PackageService packages) {
    this.offers = offers;
    this.packages = packages;
  }

  @GetMapping("/package-offers")
  @Operation(summary = "Catalogue des forfaits")
  public List<OfferView> offers(@RequestParam(defaultValue = "false") boolean activeOnly) {
    return offers.list(activeOnly).stream().map(OfferView::of).toList();
  }

  @PostMapping("/package-offers")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Créer un forfait au catalogue (admin)")
  public OfferView createOffer(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody OfferInput in) {
    return OfferView.of(offers.create(me.id(), draft(in)));
  }

  @PutMapping("/package-offers/{id}")
  @Operation(summary = "Modifier ou retirer un forfait du catalogue (admin)")
  public OfferView updateOffer(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @Valid @RequestBody OfferInput in) {
    return OfferView.of(offers.update(me.id(), id, draft(in)));
  }

  @GetMapping("/packages")
  @Operation(
      summary = "Suivi des soldes de tous les élèves",
      description = "alert : LOW_BALANCE, EXPIRING_SOON, EXHAUSTED ou EXPIRED ; vide = tous")
  public OverviewView overview(
      @RequestParam(required = false) PackageAlert alert,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return OverviewView.of(packages.overview(alert, page, size));
  }

  @GetMapping("/students/{studentId}/packages")
  @Operation(summary = "Forfaits d'un élève, du plus récent au plus ancien")
  public List<PackageView> history(@PathVariable UUID studentId) {
    return packages.history(studentId).stream().map(PackageView::of).toList();
  }

  @PostMapping("/students/{studentId}/packages")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Attribuer un forfait du catalogue à un élève")
  public PackageView assign(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID studentId,
      @Valid @RequestBody AssignInput in) {
    return PackageView.of(packages.assign(me.id(), studentId, in.offerId(), in.startsOn()));
  }

  @PostMapping("/students/{studentId}/packages/{packageId}/extensions")
  @Operation(summary = "Prolonger la validité (motif obligatoire)")
  public PackageView extend(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID studentId,
      @PathVariable UUID packageId,
      @Valid @RequestBody ExtensionInput in) {
    return PackageView.of(
        packages.extend(me.id(), studentId, packageId, in.newExpiresOn(), in.reason().trim()));
  }

  @PostMapping("/students/{studentId}/packages/{packageId}/adjustments")
  @Operation(summary = "Ajouter ou retirer des minutes (motif obligatoire, Idempotency-Key)")
  public PackageView adjust(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID studentId,
      @PathVariable UUID packageId,
      @RequestHeader("Idempotency-Key") UUID idempotencyKey,
      @Valid @RequestBody AdjustmentInput in) {
    if (in.minutes() == 0)
      throw new ApiException(ApiException.Kind.INVALID, "ZERO_ADJUSTMENT", "Ajustement nul.");
    return PackageView.of(
        packages.adjust(
            me.id(), studentId, packageId, in.minutes(), in.reason().trim(), idempotencyKey));
  }

  @GetMapping("/students/{studentId}/packages/{packageId}/ledger")
  @Operation(summary = "Historique des mouvements d'heures d'un forfait")
  public List<LedgerView> ledger(@PathVariable UUID studentId, @PathVariable UUID packageId) {
    return packages.ledgerOf(studentId, packageId).stream().map(LedgerView::of).toList();
  }

  private static OfferDraft draft(OfferInput in) {
    return new OfferDraft(
        in.name(), in.licenseCategory(), in.drivingMinutes(), in.mockExams(), in.validityDays(),
        in.active());
  }
}
