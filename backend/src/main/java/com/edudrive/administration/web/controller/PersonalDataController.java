package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.PersonalDataExportService;
import com.edudrive.administration.application.service.PersonalDataExportService.ExportFile;
import com.edudrive.administration.domain.port.FileStorage;
import com.edudrive.security.AuthenticatedUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "M1 - Données personnelles")
@SecurityRequirement(name = "bearerAuth")
public class PersonalDataController {
  private static final Logger log = LoggerFactory.getLogger(PersonalDataController.class);

  private final PersonalDataExportService exports;
  private final FileStorage storage;
  private final ObjectMapper json;

  public PersonalDataController(PersonalDataExportService exports, FileStorage storage, ObjectMapper json) {
    this.exports = exports;
    this.storage = storage;
    this.json = json.copy().enable(SerializationFeature.INDENT_OUTPUT);
  }

  @GetMapping(value = "/personal-data", produces = "application/zip")
  @Operation(
      summary = "Exporter mes données personnelles (RGPD) : archive ZIP",
      description = "donnees.json (une section par domaine) et mes fichiers. Une demande toutes les 5 minutes.")
  public ResponseEntity<StreamingResponseBody> export(@AuthenticationPrincipal AuthenticatedUser me) {
    var export = exports.prepare(me.id()); // droits, fréquence et collecte, dans une transaction
    StreamingResponseBody body =
        out -> {
          var missing = new ArrayList<String>();
          try (var zip = new ZipOutputStream(out)) {
            for (ExportFile f : export.files()) {
              var content = storage.open(f.storageKey());
              if (content.isEmpty()) {
                missing.add(f.path());
                continue;
              }
              try (InputStream in = content.get()) {
                zip.putNextEntry(new ZipEntry("fichiers/" + f.path()));
                in.transferTo(zip);
                zip.closeEntry();
              } catch (IOException e) {
                log.warn("Fichier {} illisible pendant l'export", f.path(), e);
                missing.add(f.path());
              }
            }
            var document = new LinkedHashMap<>(export.document());
            if (!missing.isEmpty()) document.put("missingFiles", missing);
            zip.putNextEntry(new ZipEntry("donnees.json"));
            zip.write(json.writeValueAsBytes(document));
            zip.closeEntry();
          }
        };
    String name = "edudrive-mes-donnees-" + LocalDate.now() + ".zip";
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType("application/zip"))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .header(HttpHeaders.CACHE_CONTROL, "no-store")
        .body(body);
  }
}
