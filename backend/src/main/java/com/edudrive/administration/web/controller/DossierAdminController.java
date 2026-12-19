package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.DossierService;
import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.web.dto.DossierDtos.*;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Dossiers élèves pour le secrétariat et l'admin (règle /api/v1/admin/** de SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/students/{studentId}")
@Tag(name = "M1 - Dossiers et pièces justificatives")
@SecurityRequirement(name = "bearerAuth")
public class DossierAdminController {
  private final DossierService dossiers;
  private final SchoolCalendar calendar;

  public DossierAdminController(DossierService dossiers, SchoolCalendar calendar) {
    this.dossiers = dossiers;
    this.calendar = calendar;
  }

  private static String base(UUID studentId) {
    return "/api/v1/admin/students/" + studentId + "/documents";
  }

  @GetMapping("/dossier")
  @Operation(summary = "Dossier de l'élève : pièces et liste des pièces obligatoires (consultation tracée)")
  public DossierView dossier(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID studentId) {
    return DossierView.of(dossiers.dossierForStaff(me.id(), studentId), calendar.today(), base(studentId));
  }

  @PostMapping(path = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Déposer une pièce au guichet (PDF, JPG, PNG ; 5 Mo)")
  public DocumentView upload(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID studentId,
      @RequestParam DocumentType type,
      @RequestParam(required = false) LocalDate expiresOn,
      @RequestPart("file") MultipartFile file)
      throws IOException {
    try (var in = file.getInputStream()) {
      var doc = dossiers.upload(me.id(), studentId, type, expiresOn, in, file.getOriginalFilename());
      return DocumentView.of(doc, calendar.today(), base(studentId));
    }
  }

  @GetMapping("/documents/{documentId}/content")
  @Operation(summary = "Télécharger une pièce (tracé)")
  public ResponseEntity<InputStreamResource> download(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID studentId, @PathVariable UUID documentId) {
    return Downloads.of(dossiers.download(me.id(), studentId, documentId));
  }

  @PutMapping("/documents/{documentId}/review")
  @Operation(summary = "Valider ou refuser une pièce (refus motivé)")
  public DocumentView review(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID studentId,
      @PathVariable UUID documentId,
      @Valid @RequestBody ReviewInput in) {
    var doc =
        dossiers.review(
            me.id(), studentId, documentId, in.decision() == Decision.VALIDATED, in.reason(),
            in.expiresOn(), in.expectedVersion());
    return DocumentView.of(doc, calendar.today(), base(studentId));
  }
}
