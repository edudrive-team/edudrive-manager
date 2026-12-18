package com.edudrive.users.web.controller;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.application.service.ProfilePhotoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Photo de profil ; lecture uniquement par l'API, avec contrôle des droits. */
@RestController
@Tag(name = "M1 - Profil")
@SecurityRequirement(name = "bearerAuth")
public class ProfilePhotoController {
  private final ProfilePhotoService photos;

  public ProfilePhotoController(ProfilePhotoService photos) {
    this.photos = photos;
  }

  public static String pathOf(UUID userId) {
    return "/api/v1/users/" + userId + "/photo";
  }

  @PutMapping(path = "/api/v1/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(summary = "Envoyer ou remplacer ma photo (JPG ou PNG, 2 Mo)")
  public Map<String, Object> replace(
      @AuthenticationPrincipal AuthenticatedUser me, @RequestPart("file") MultipartFile file)
      throws IOException {
    try (var in = file.getInputStream()) {
      var photo = photos.replace(me.id(), in, file.getOriginalFilename());
      return Map.of("photoPath", pathOf(me.id()), "updatedAt", photo.updatedAt());
    }
  }

  @DeleteMapping("/api/v1/me/photo")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Retirer ma photo")
  public void remove(@AuthenticationPrincipal AuthenticatedUser me) {
    photos.remove(me.id());
  }

  @GetMapping("/api/v1/users/{userId}/photo")
  @Operation(summary = "Photo d'un utilisateur (lui-même, secrétariat, admin, moniteur référent)")
  public ResponseEntity<InputStreamResource> get(
      @AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID userId) {
    var photo = photos.open(me.id(), userId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(photo.meta().contentType()))
        .cacheControl(CacheControl.noStore())
        .header("X-Content-Type-Options", "nosniff")
        .header("Content-Security-Policy", "default-src 'none'; sandbox")
        .body(new InputStreamResource(photo.content()));
  }
}
