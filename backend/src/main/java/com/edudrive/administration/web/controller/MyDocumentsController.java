package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.DossierService;
import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.web.dto.DossierDtos.DocumentView;
import com.edudrive.administration.web.dto.DossierDtos.DossierView;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.model.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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

/** Pièces de l'élève connecté (cahier §3.3.1). */
@RestController
@RequestMapping("/api/v1/me/documents")
@Tag(name = "M1 - Dossiers et pièces justificatives")
@SecurityRequirement(name = "bearerAuth")
public class MyDocumentsController {
  private static final String BASE = "/api/v1/me/documents";
  private final DossierService dossiers;
  private final SchoolCalendar calendar;

  public MyDocumentsController(DossierService dossiers, SchoolCalendar calendar) {
    this.dossiers = dossiers;
    this.calendar = calendar;
  }

  /** Seul un élève a un dossier. */
  private static UUID student(AuthenticatedUser me) {
    if (me.role() != UserRole.STUDENT)
      throw new ApiException(ApiException.Kind.FORBIDDEN, "FORBIDDEN", "Réservé aux élèves.");
    return me.id();
  }

  @GetMapping
  @Operation(summary = "Mon dossier : mes pièces et celles qui manquent")
  public DossierView mine(@AuthenticationPrincipal AuthenticatedUser me) {
    return DossierView.of(dossiers.ownDossier(student(me)), calendar.today(), BASE);
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Envoyer une pièce (PDF, JPG, PNG ; 5 Mo)")
  public DocumentView upload(
      @AuthenticationPrincipal AuthenticatedUser me,
      @RequestParam DocumentType type,
      @RequestParam(required = false) LocalDate expiresOn,
      @RequestPart("file") MultipartFile file)
      throws IOException {
    UUID id = student(me);
    try (var in = file.getInputStream()) {
      return DocumentView.of(
          dossiers.upload(id, id, type, expiresOn, in, file.getOriginalFilename()), calendar.today(), BASE);
    }
  }

  @GetMapping("/{documentId}/content")
  @Operation(summary = "Télécharger une de mes pièces (tracé)")
  public ResponseEntity<InputStreamResource> download(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID documentId) {
    UUID id = student(me);
    return Downloads.of(dossiers.download(id, id, documentId));
  }

  @DeleteMapping("/{documentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Retirer une pièce encore en attente de relecture")
  public void delete(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID documentId) {
    dossiers.deleteOwnPending(student(me), documentId);
  }
}
