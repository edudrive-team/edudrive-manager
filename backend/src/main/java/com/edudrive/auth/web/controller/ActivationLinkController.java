package com.edudrive.auth.web.controller;

import com.edudrive.auth.application.service.RegistrationService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Lien de l'email d'activation : ouvert dans un navigateur, il répond par une page et non du JSON. */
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
      summary = "Activer le compte depuis le lien de l'email (page HTML) ; n'ouvre pas de session",
      description = "410 si le lien est inconnu, expiré ou déjà utilisé.")
  public ResponseEntity<String> activate(@RequestParam(required = false) String token) {
    return registration.activateByLink(token)
        ? page(
            HttpStatus.OK,
            "Compte activé",
            "<p>Votre compte est activé. Connectez-vous dans l'application EduDrive.</p>")
        : page(
            HttpStatus.GONE,
            "Lien expiré ou déjà utilisé",
            "<p>Si votre compte est déjà activé, connectez-vous dans l'application EduDrive.</p>"
                + "<p>Sinon, demandez un nouveau code depuis l'application.</p>");
  }

  /** Spring répondrait à HEAD en exécutant le GET : un aperçu de lien activerait le compte. */
  @Hidden
  @RequestMapping(method = RequestMethod.HEAD)
  public ResponseEntity<Void> preview() {
    return ResponseEntity.ok().contentType(HTML).build();
  }

  /** Textes fixes : rien de la requête n'est repris dans la page. */
  private static ResponseEntity<String> page(HttpStatus status, String title, String body) {
    return ResponseEntity.status(status)
        .contentType(HTML)
        .cacheControl(CacheControl.noStore())
        .header("Referrer-Policy", "no-referrer")
        .header("Content-Security-Policy", "default-src 'none'; style-src 'self'; base-uri 'none'")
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
