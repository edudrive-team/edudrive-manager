package com.edudrive.administration.web.controller;

import static com.edudrive.administration.web.dto.ErasureDtos.*;

import com.edudrive.administration.application.service.ErasureService;
import com.edudrive.administration.domain.model.ErasureRequest;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "M1 - Données personnelles")
@SecurityRequirement(name = "bearerAuth")
public class ErasureController {
  private final ErasureService erasure;

  public ErasureController(ErasureService erasure) {
    this.erasure = erasure;
  }

  @PostMapping("/me/erasure-request")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Élève : demander l'effacement de mes données (validé ensuite par l'admin)")
  public RequestView request(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody(required = false) RequestInput in) {
    return RequestView.of(erasure.request(me.id(), in == null ? null : in.reason()));
  }

  @GetMapping("/me/erasure-request")
  @Operation(summary = "Élève : ma dernière demande d'effacement")
  public RequestView mine(@AuthenticationPrincipal AuthenticatedUser me) {
    return RequestView.of(erasure.mine(me.id()));
  }

  @DeleteMapping("/me/erasure-request")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Élève : annuler ma demande tant qu'elle n'est pas traitée")
  public void cancel(@AuthenticationPrincipal AuthenticatedUser me) {
    erasure.cancel(me.id());
  }

  @GetMapping("/admin/erasure-requests")
  @Operation(summary = "Admin : demandes d'effacement (par défaut, celles à traiter)")
  public PageView list(
      @RequestParam(defaultValue = "REQUESTED") ErasureRequest.Status status,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return PageView.of(erasure.list(status, page, size));
  }

  @GetMapping("/admin/erasure-requests/{id}")
  @Operation(summary = "Admin : une demande et ce qui empêche de l'exécuter")
  public ReviewView review(@PathVariable UUID id) {
    return ReviewView.of(erasure.review(id));
  }

  @PostMapping("/admin/erasure-requests/{id}/approve")
  @Operation(summary = "Admin : valider ; anonymise le compte dans tous les domaines (irréversible)")
  public RequestView approve(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id, @Valid @RequestBody ApproveInput in) {
    return RequestView.of(erasure.approve(me.id(), id, in.expectedVersion()));
  }

  @PostMapping("/admin/erasure-requests/{id}/reject")
  @Operation(summary = "Admin : refuser avec un motif")
  public RequestView reject(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id, @Valid @RequestBody RejectInput in) {
    return RequestView.of(erasure.reject(me.id(), id, in.expectedVersion(), in.reason()));
  }
}
