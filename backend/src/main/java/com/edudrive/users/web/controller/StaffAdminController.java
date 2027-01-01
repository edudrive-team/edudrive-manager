package com.edudrive.users.web.controller;

import com.edudrive.security.AuthenticatedUser;
import static com.edudrive.users.web.dto.UserDtos.*;

import com.edudrive.users.application.service.AccountStatusService;
import com.edudrive.users.application.service.StaffAdminService.NewStaff;
import com.edudrive.users.application.service.StaffAdminService;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Personnel (cahier §3.4.2) et statut des comptes (§3.4.1). Lecture : admin et secrétaire ;
 * modifications : admin seul (règles dans SecurityConfig).
 */
@RestController
@Validated
@RequestMapping("/api/v1/admin")
@Tag(name = "M1 - Personnel et comptes")
@SecurityRequirement(name = "bearerAuth")
public class StaffAdminController {
  private final StaffAdminService staff;
  private final AccountStatusService statuses;

  public StaffAdminController(StaffAdminService staff, AccountStatusService statuses) {
    this.staff = staff;
    this.statuses = statuses;
  }

  @PostMapping("/staff")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Créer un moniteur, un secrétaire ou un administrateur ; il reçoit un lien d'invitation")
  public StaffView create(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody CreateStaffInput in) {
    return StaffView.of(
        staff.create(
            me.id(),
            new NewStaff(
                in.role(),
                in.email(),
                in.phone(),
                in.firstName(),
                in.lastName(),
                in.categories())));
  }

  @GetMapping("/staff")
  @Operation(summary = "Lister le personnel, par exemple les moniteurs pour choisir un référent")
  public PageView<StaffView> search(
      @RequestParam(required = false) UserRole role,
      @RequestParam(required = false) @Size(max = 100) String q,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return PageView.of(staff.search(role, q, page, size), StaffView::of);
  }

  @GetMapping("/staff/{id}")
  @Operation(summary = "Consulter un membre du personnel")
  public StaffView get(@PathVariable UUID id) {
    return StaffView.of(staff.get(id));
  }

  @PutMapping("/staff/{id}")
  @Operation(summary = "Modifier les coordonnées d'un membre du personnel")
  public StaffView update(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateStaffInput in) {
    return StaffView.of(
        staff.update(
            me.id(), id, in.expectedVersion(), in.firstName(), in.lastName(), in.email(),
            in.phone()));
  }

  @PostMapping("/staff/{id}/invitation")
  @Operation(
      summary = "Renvoyer l'invitation d'un membre du personnel (une par minute)",
      description = "Le lien précédent ne fonctionne plus. 409 si le compte n'attend pas d'activation.")
  public StaffView invite(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
    return StaffView.of(staff.resendInvitation(me.id(), id));
  }

  @PostMapping("/staff/{id}/contacts/{type}/code")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Envoyer un nouveau code au contact en attente d'un membre du personnel")
  public void contactCode(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @PathVariable ContactIdentifier.Type type) {
    staff.sendContactCode(me.id(), id, type);
  }

  @PostMapping("/staff/{id}/contacts/{type}/confirm")
  @Operation(summary = "Confirmer le contact en attente d'un membre du personnel, avec le code que la personne a reçu")
  public StaffView confirmContact(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @PathVariable ContactIdentifier.Type type,
      @Valid @RequestBody ContactCodeInput in) {
    return StaffView.of(staff.confirmContact(me.id(), id, type, in.code()));
  }

  @DeleteMapping("/staff/{id}/contacts/{type}")
  @Operation(summary = "Annuler le changement de contact en attente d'un membre du personnel")
  public StaffView cancelContact(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @PathVariable ContactIdentifier.Type type) {
    return StaffView.of(staff.cancelContactChange(me.id(), id, type));
  }

  @PutMapping("/staff/{id}/categories")
  @Operation(summary = "Définir les catégories de permis enseignées par un moniteur")
  public StaffView categories(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @Valid @RequestBody CategoriesInput in) {
    return StaffView.of(staff.setCategories(me.id(), id, in.expectedVersion(), in.categories()));
  }

  @PutMapping("/accounts/{id}/status")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Activer, désactiver ou verrouiller un compte ; ferme ses sessions")
  public void status(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @Valid @RequestBody StatusInput in) {
    statuses.change(me.id(), id, in.status());
  }
}
