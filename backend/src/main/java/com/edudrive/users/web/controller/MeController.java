package com.edudrive.users.web.controller;

import static com.edudrive.users.web.dto.UserDtos.*;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.application.service.ProfileService;
import com.edudrive.users.application.service.ProfileService.MyProfile;
import com.edudrive.users.application.service.ProfileService.ProfileChange;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.port.Reauthentication.Proof;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "M1 - Profil")
@SecurityRequirement(name = "bearerAuth")
public class MeController {
  private final ProfileService profiles;

  public MeController(ProfileService profiles) {
    this.profiles = profiles;
  }

  @GetMapping
  @Operation(summary = "Mon profil")
  public MeView get(@AuthenticationPrincipal AuthenticatedUser me) {
    return view(profiles.get(me.id()));
  }

  @PutMapping
  @Operation(
      summary =
          "Modifier mon nom, mes contacts et, avant toute leçon confirmée, ma catégorie visée",
      description =
          "Un nouvel email ou téléphone reste en attente (pendingEmail, pendingPhone) jusqu'à la saisie"
              + " du code qui lui est envoyé ; l'ancien sert d'ici là. Changer ou retirer un contact exige"
              + " currentPassword (mêmes essais que la connexion) ou, si hasPassword est faux, googleIdToken"
              + " issu d'une connexion Google de moins de 5 minutes.")
  public MeView update(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody UpdateMeInput in) {
    return view(
        profiles.update(
            me.id(),
            new ProfileChange(
                in.expectedVersion(),
                in.firstName(),
                in.lastName(),
                in.email(),
                in.phone(),
                in.licenseCategory(),
                new Proof(in.currentPassword(), in.googleIdToken()))));
  }

  @PostMapping("/contacts/{type}/code")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Recevoir un nouveau code sur mon contact en attente (un par minute)")
  public void contactCode(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable ContactIdentifier.Type type) {
    profiles.sendContactCode(me.id(), type);
  }

  @PostMapping("/contacts/{type}/confirm")
  @Operation(summary = "Confirmer mon nouvel email ou téléphone avec le code reçu dessus")
  public MeView confirmContact(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable ContactIdentifier.Type type,
      @Valid @RequestBody ContactCodeInput in) {
    return view(profiles.confirmContact(me.id(), type, in.code()));
  }

  @DeleteMapping("/contacts/{type}")
  @Operation(summary = "Renoncer à un changement d'email ou de téléphone en attente")
  public MeView cancelContact(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable ContactIdentifier.Type type) {
    return view(profiles.cancelContactChange(me.id(), type));
  }

  private static MeView view(MyProfile p) {
    var a = p.account();
    return new MeView(
        a.id(),
        a.role(),
        a.firstName(),
        a.lastName(),
        a.email(),
        a.phone(),
        p.contacts().pendingEmail(),
        p.contacts().pendingPhone(),
        p.hasPassword(),
        a.version(),
        p.student()
            .map(
                s ->
                    new MeView.StudentPart(
                        s.licenseCategory(),
                        s.status(),
                        s.referentInstructorId(),
                        p.categoryLocked()))
            .orElse(null),
        p.hasPhoto() ? ProfilePhotoController.pathOf(a.id()) : null);
  }
}
