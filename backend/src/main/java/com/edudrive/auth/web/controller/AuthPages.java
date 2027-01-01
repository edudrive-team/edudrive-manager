package com.edudrive.auth.web.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Pages ouvertes depuis un lien d'email. Les appelants n'y mettent jamais un texte de la requête. */
final class AuthPages {
  private static final MediaType HTML = MediaType.parseMediaType("text/html;charset=UTF-8");

  private AuthPages() {}

  static ResponseEntity<String> page(HttpStatus status, String title, String body) {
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
