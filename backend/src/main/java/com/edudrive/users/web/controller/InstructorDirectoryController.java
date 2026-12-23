package com.edudrive.users.web.controller;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.application.service.InstructorDirectoryService;
import com.edudrive.users.web.dto.UserDtos.InstructorView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Annuaire des moniteurs pour la réservation : aucune coordonnée personnelle. */
@RestController
@Validated
@RequestMapping("/api/v1/instructors")
@Tag(name = "M1 - Personnel et comptes")
@SecurityRequirement(name = "bearerAuth")
public class InstructorDirectoryController {
  private final InstructorDirectoryService instructors;

  public InstructorDirectoryController(InstructorDirectoryService instructors) {
    this.instructors = instructors;
  }

  @GetMapping
  @Operation(
      summary = "Moniteurs actifs habilités",
      description =
          "Élève en formation (statut ACTIVE) : moniteurs habilités pour sa catégorie, le paramètre"
              + " licenseCategory est ignoré ; autre élève : 403 STUDENT_NOT_ACTIVE. Personnel :"
              + " tous les moniteurs actifs, filtrables par catégorie. Réponse : identifiant, nom et"
              + " catégories, sans email ni téléphone.")
  public List<InstructorView> list(
      @AuthenticationPrincipal AuthenticatedUser me,
      @Parameter(description = "Catégorie de permis (personnel uniquement), par exemple B")
          @RequestParam(required = false)
          @Size(max = 30)
          String licenseCategory) {
    return instructors.list(me, licenseCategory).stream().map(InstructorView::of).toList();
  }
}
