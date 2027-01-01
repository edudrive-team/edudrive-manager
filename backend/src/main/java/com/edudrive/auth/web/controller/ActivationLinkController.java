package com.edudrive.auth.web.controller;

import com.edudrive.auth.application.service.RegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Lien de l'email d'activation : ouvert dans un navigateur, il répond par des pages et non du JSON.
 * Ouvrir le lien ne change rien : une messagerie qui le visite pour l'analyser n'active pas le compte.
 */
@RestController
@RequestMapping("/api/v1/auth/activate/link")
@Tag(name = "M1 - Authentification")
public class ActivationLinkController {
  private static final MediaType HTML = MediaType.parseMediaType("text/html;charset=UTF-8");

  private final RegistrationService registration;

  public ActivationLinkController(RegistrationService registration) {
    this.registration = registration;
  }

  @GetMapping
  @Operation(
      summary = "Page du lien de l'email : mot de passe à saisir, ou inscription à annuler",
      description = "Sans effet sur le compte. 410 si le lien est inconnu, expiré ou déjà utilisé.")
  public ResponseEntity<String> open(@RequestParam(required = false) String token) {
    return registration.linkUsable(token) ? form(HttpStatus.OK, token, "") : gone();
  }

  @PostMapping(consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  @Operation(
      summary = "Activer le compte avec le mot de passe choisi à l'inscription (formulaire de la page)",
      description =
          "N'ouvre pas de session. 401 : mot de passe incorrect ; 429 : trop d'échecs, même compteur que"
              + " la connexion ; 410 : lien inconnu, expiré ou déjà utilisé.")
  public ResponseEntity<String> activate(
      @RequestParam(required = false) String token,
      @RequestParam(required = false) String password) {
    return switch (registration.activateByLink(token, password)) {
      case ACTIVATED ->
          page(
              HttpStatus.OK,
              "Compte activé",
              "<p>Votre compte est activé. Connectez-vous dans l'application EduDrive.</p>");
      case WRONG_PASSWORD ->
          form(HttpStatus.UNAUTHORIZED, token, "Mot de passe incorrect. Le compte n'est pas activé.");
      case LOCKED ->
          form(
              HttpStatus.TOO_MANY_REQUESTS,
              token,
              "Trop d'essais. Réessayez plus tard ; si le lien a expiré entre-temps, demandez un nouveau"
                  + " code depuis l'application.");
      case INVALID_LINK -> gone();
    };
  }

  @PostMapping("/cancel")
  @Operation(
      summary = "« Je n'ai pas créé ce compte » : supprimer l'inscription en attente",
      description = "410 si le lien est inconnu, expiré ou déjà utilisé. Un compte activé n'est jamais touché.")
  public ResponseEntity<String> cancel(@RequestParam(required = false) String token) {
    return registration.cancelByLink(token)
        ? page(
            HttpStatus.OK,
            "Inscription annulée",
            "<p>Le compte en attente a été supprimé. Vous n'avez rien d'autre à faire.</p>")
        : gone();
  }

  private static ResponseEntity<String> gone() {
    return page(
        HttpStatus.GONE,
        "Lien expiré ou déjà utilisé",
        "<p>Si votre compte est déjà activé, connectez-vous dans l'application EduDrive.</p>"
            + "<p>Sinon, demandez un nouveau code depuis l'application.</p>");
  }

  /**
   * token : reconnu par le service, donc un jeton que nous avons émis (lettres, chiffres, - et _). Rien
   * d'autre de la requête n'est repris dans la page.
   */
  private static ResponseEntity<String> form(HttpStatus status, String token, String error) {
    return page(
        status,
        "Activer mon compte",
        """
        <form method="post" action="/api/v1/auth/activate/link">
            <input type="hidden" name="token" value="%1$s">
            <label>Mot de passe <input name="password" type="password" maxlength="200" autocomplete="current-password" required autofocus></label>
            <p class="hint">Le mot de passe choisi à l'inscription.</p>
            <p class="error" role="alert">%2$s</p>
            <button>Activer mon compte</button>
          </form>
          <form method="post" action="/api/v1/auth/activate/link/cancel">
            <input type="hidden" name="token" value="%1$s">
            <p class="hint other">Vous n'êtes pas à l'origine de cette inscription ? Annulez-la : le compte en attente sera supprimé.</p>
            <button class="secondary">Je n'ai pas créé ce compte</button>
          </form>"""
            .formatted(token, error));
  }

  private static ResponseEntity<String> page(HttpStatus status, String title, String body) {
    return ResponseEntity.status(status)
        .contentType(HTML)
        .cacheControl(CacheControl.noStore())
        .header("Referrer-Policy", "no-referrer")
        .header("X-Frame-Options", "DENY")
        .header(
            "Content-Security-Policy",
            "default-src 'none'; style-src 'self'; form-action 'self'; base-uri 'none';"
                + " frame-ancestors 'none'")
        .body(
            """
            <!DOCTYPE html>
            <html lang="fr">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <meta name="robots" content="noindex">
              <title>%1$s</title>
              <link rel="stylesheet" href="/activation.css">
            </head>
            <body>
            <main>
              <h1>%1$s</h1>
              %2$s
            </main>
            </body>
            </html>
            """
                .formatted(title, body));
  }
}
