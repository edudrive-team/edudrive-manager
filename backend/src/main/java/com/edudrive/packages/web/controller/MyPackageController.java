package com.edudrive.packages.web.controller;

import static com.edudrive.packages.web.dto.PackageDtos.*;

import com.edudrive.packages.application.service.PackageService;
import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Vue élève de son forfait (cahier §3.1.5). */
@RestController
@RequestMapping("/api/v1/me/package")
@Tag(name = "M1 - Forfaits")
@SecurityRequirement(name = "bearerAuth")
public class MyPackageController {
  private final PackageService packages;

  public MyPackageController(PackageService packages) {
    this.packages = packages;
  }

  @GetMapping
  @Operation(summary = "Mon forfait : solde, validité et alertes (solde faible, expiration proche)")
  public PackageView current(@AuthenticationPrincipal AuthenticatedUser me) {
    return packages
        .current(me.id())
        .map(PackageView::of)
        .orElseThrow(
            () ->
                new ApiException(
                    ApiException.Kind.NOT_FOUND, "NO_PACKAGE", "Aucun forfait attribué."));
  }

  @GetMapping("/ledger")
  @Operation(summary = "Historique de consommation de mon forfait")
  public List<LedgerView> ledger(@AuthenticationPrincipal AuthenticatedUser me) {
    return packages.myLedger(me.id()).stream().map(LedgerView::of).toList();
  }
}
