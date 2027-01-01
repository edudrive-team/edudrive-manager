package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.LicenseCategoryService;
import com.edudrive.administration.domain.model.LicenseCategory;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Catégories de permis (cahier §3.4.2). Droits dans SecurityConfig. */
@RestController
@Tag(name = "M1 - Configuration de l'auto-école")
public class LicenseCategoryController {
  public record OfferedCategory(String code, String label) {}

  public record CategoryInput(@NotNull Boolean active) {}

  private final LicenseCategoryService categories;

  public LicenseCategoryController(LicenseCategoryService categories) {
    this.categories = categories;
  }

  @GetMapping("/api/v1/school/license-categories")
  @Operation(summary = "Catégories de permis proposées par l'école (public)")
  public List<OfferedCategory> offered() {
    return categories.offered().stream().map(c -> new OfferedCategory(c.code(), c.label())).toList();
  }

  @GetMapping("/api/v1/admin/license-categories")
  @SecurityRequirement(name = "bearerAuth")
  @Operation(summary = "Toutes les catégories, y compris désactivées (admin)")
  public List<LicenseCategory> all() {
    return categories.all();
  }

  @PutMapping("/api/v1/admin/license-categories/{code}")
  @SecurityRequirement(name = "bearerAuth")
  @Operation(summary = "Activer ou désactiver une catégorie (admin) ; renvoie la liste à jour")
  public List<LicenseCategory> update(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable String code,
      @Valid @RequestBody CategoryInput in) {
    return categories.setActive(me.id(), code, in.active());
  }
}
