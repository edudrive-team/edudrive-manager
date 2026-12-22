package com.edudrive.administration.web.dto;

import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.domain.model.Dossier;
import com.edudrive.administration.domain.model.StudentDocument;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Vues du dossier : jamais la clé de stockage, seulement l'adresse de téléchargement de l'API. */
public final class DossierDtos {
  private DossierDtos() {}

  public enum Decision {
    VALIDATED,
    REJECTED
  }

  public record ReviewInput(
      @NotNull Decision decision,
      @Size(max = 255) String reason,
      LocalDate expiresOn,
      @NotNull Long expectedVersion) {}

  public record DocumentView(
      UUID id,
      DocumentType type,
      String typeLabel,
      StudentDocument.Display status,
      LocalDate expiresOn,
      String fileName,
      String contentType,
      long sizeBytes,
      String sha256,
      UUID uploadedBy,
      Instant uploadedAt,
      UUID reviewedBy,
      Instant reviewedAt,
      String rejectionReason,
      String downloadPath,
      long version) {
    public static DocumentView of(StudentDocument d, LocalDate today, String basePath) {
      return new DocumentView(
          d.id(), d.type(), d.type().label(), d.displayStatus(today), d.expiresOn(),
          d.file().originalName(), d.file().type().mediaType(), d.file().sizeBytes(), d.file().sha256(),
          d.uploadedBy(), d.uploadedAt(), d.reviewedBy(), d.reviewedAt(), d.rejectionReason(),
          basePath + "/" + d.id() + "/content", d.version());
    }
  }

  public record ItemView(DocumentType type, String label, boolean required, Dossier.ItemStatus status, UUID documentId) {}

  public record DossierView(UUID studentId, boolean complete, List<ItemView> checklist, List<DocumentView> documents) {
    public static DossierView of(Dossier d, LocalDate today, String basePath) {
      return new DossierView(
          d.studentId(), d.complete(),
          d.checklist().stream()
              .map(i -> new ItemView(i.type(), i.type().label(), i.required(), i.status(), i.documentId()))
              .toList(),
          d.documents().stream().map(doc -> DocumentView.of(doc, today, basePath)).toList());
    }
  }
}
