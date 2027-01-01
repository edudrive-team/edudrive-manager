package com.edudrive.auth.web.controller;

import static com.edudrive.auth.web.controller.AuthPages.page;

import com.edudrive.auth.application.service.InvitationService;
import com.edudrive.security.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Lien d'invitation d'un compte créé par l'école : des pages, pas du JSON. */
@RestController
@RequestMapping("/api/v1/auth/invitation")
@Tag(name = "M1 - Authentification")
public class InvitationController {
  private final InvitationService invitations;

  public InvitationController(InvitationService invitations) {
    this.invitations = invitations;
  }

  @GetMapping
  @Operation(
      summary = "Page du lien d'invitation : choisir son mot de passe",
      description = "Sans effet sur le compte. 410 si le lien est inconnu, expiré, remplacé ou déjà utilisé.")
  public ResponseEntity<String> open(@RequestParam(required = false) String token) {
    return invitations.usable(token) ? form(HttpStatus.OK, token, "") : gone();
  }

  @PostMapping(consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  @Operation(
      summary = "Choisir son mot de passe et activer le compte (formulaire de la page)",
      description =
          "N'ouvre pas de session. 400 : mot de passe trop faible ou confirmation différente, le lien"
              + " reste valable ; 410 : lien inconnu, expiré, remplacé ou déjà utilisé.")
  public ResponseEntity<String> accept(
      @RequestParam(required = false) String token,
      @RequestParam(defaultValue = "") String password,
      @RequestParam(defaultValue = "") String confirmation) {
    if (!invitations.usable(token)) return gone();
    if (!password.equals(confirmation))
      return form(HttpStatus.BAD_REQUEST, token, "Les deux mots de passe sont différents.");
    if (password.length() > 200)
      return form(HttpStatus.BAD_REQUEST, token, "Mot de passe trop long.");
    try {
      if (!invitations.accept(token, password)) return gone();
    } catch (ApiException weak) {
      if (!"WEAK_PASSWORD".equals(weak.getCode())) throw weak;
      // Texte du serveur : il énumère les règles manquantes, jamais la saisie.
      return form(HttpStatus.BAD_REQUEST, token, weak.getMessage());
    }
    return page(
        HttpStatus.OK,
        "Compte activé",
        "<p>Votre compte est activé. Connectez-vous dans l'application EduDrive avec le contact qui a"
            + " reçu ce lien et votre mot de passe.</p>");
  }

  private static ResponseEntity<String> gone() {
    return page(
        HttpStatus.GONE,
        "Lien expiré ou déjà utilisé",
        "<p>Si votre compte est déjà activé, connectez-vous dans l'application EduDrive.</p>"
            + "<p>Sinon, demandez à l'auto-école de vous renvoyer l'invitation.</p>");
  }

  /** token : reconnu par le service, donc un jeton que nous avons émis. */
  private static ResponseEntity<String> form(HttpStatus status, String token, String error) {
    return page(
        status,
        "Choisir mon mot de passe",
        """
        <form method="post" action="/api/v1/auth/invitation">
            <input type="hidden" name="token" value="%1$s">
            <label>Mot de passe <input name="password" type="password" maxlength="200" autocomplete="new-password" required autofocus></label>
            <p class="hint">8 caractères minimum, une majuscule, un chiffre et un caractère spécial.</p>
            <label>Confirmer le mot de passe <input name="confirmation" type="password" maxlength="200" autocomplete="new-password" required></label>
            <p class="error" role="alert">%2$s</p>
            <button>Activer mon compte</button>
          </form>"""
            .formatted(token, error));
  }
}
