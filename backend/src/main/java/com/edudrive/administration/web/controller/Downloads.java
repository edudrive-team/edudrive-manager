package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.DossierService.Download;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Réponse de téléchargement d'une pièce privée. */
final class Downloads {
  private Downloads() {}

  static ResponseEntity<InputStreamResource> of(Download d) {
    var file = d.document().file();
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(file.type().mediaType()))
        .contentLength(file.sizeBytes())
        // Toujours en pièce jointe : le navigateur n'affiche ni n'exécute le contenu dans la page.
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(file.originalName(), StandardCharsets.UTF_8).build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .header(HttpHeaders.CACHE_CONTROL, "no-store")
        .header("Content-Security-Policy", "default-src 'none'; sandbox")
        .body(new InputStreamResource(d.content()));
  }
}
